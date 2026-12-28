package tn.esprit.najda.livetrackingservice.messaging;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.test.util.ReflectionTestUtils;
import tn.esprit.najda.livetrackingservice.config.RabbitMQConfig;
import tn.esprit.najda.livetrackingservice.dto.SimulateRouteRequest;
import tn.esprit.najda.livetrackingservice.messaging.event.AmbulanceAssignedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.DispatchEndedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.PatientTransportStartedEvent;
import tn.esprit.najda.livetrackingservice.model.AmbulanceTracker;
import tn.esprit.najda.livetrackingservice.model.Location;
import tn.esprit.najda.livetrackingservice.model.TargetType;
import tn.esprit.najda.livetrackingservice.repository.ProcessedEventRepository;
import tn.esprit.najda.livetrackingservice.service.GpsSimulationService;
import tn.esprit.najda.livetrackingservice.service.TrackingService;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

class AutoStartListenerTest {

    private final TrackingService tracking = mock(TrackingService.class);
    private final ProcessedEventRepository processed = mock(ProcessedEventRepository.class);
    private final GpsSimulationService simulation = mock(GpsSimulationService.class);
    private final TrackingEventListener listener = new TrackingEventListener(
            tracking, mock(TrackingEventPublisher.class), processed, simulation);

    private final Location origin = Location.builder().latitude(36.80).longitude(10.18).build();

    private AmbulanceAssignedEvent enRoute(Double destinationLat, Instant occurredAt) {
        return new AmbulanceAssignedEvent("evt-er", "AmbulanceEnRoute", "7", "3", "1", "9", "2",
                36.80, 10.18, destinationLat, destinationLat == null ? null : 10.17, occurredAt);
    }

    private PatientTransportStartedEvent transport(Double hospitalLat, Instant occurredAt) {
        return new PatientTransportStartedEvent("evt-tr", "PatientTransportStarted", "7", "3", "1", "2",
                36.81, 10.17, hospitalLat, hospitalLat == null ? null : 10.15, occurredAt);
    }

    private void transportTracks() {
        when(tracking.startHospitalTransport(any(), any(), any(), any(), any()))
                .thenReturn(AmbulanceTracker.builder().ambulanceId("1").activeIncidentId("3").build());
        when(tracking.resolveOrigin(eq("1"), any())).thenReturn(origin);
    }

    private SimulateRouteRequest started() {
        ArgumentCaptor<SimulateRouteRequest> request = ArgumentCaptor.forClass(SimulateRouteRequest.class);
        verify(simulation).startSimulation(request.capture(), eq(5000L));
        return request.getValue();
    }

    @Test
    @DisplayName("En route: patient leg simulated after 5 s towards the saved coordinates")
    void enRoute_startsPatientLeg() {
        when(tracking.resolveOrigin(eq("1"), any())).thenReturn(origin);

        listener.onAmbulanceEnRoute(enRoute(36.82, Instant.now()));

        verify(tracking).startMissionTracking(eq("1"), eq("3"), eq("7"), eq("9"), eq("2"), eq(origin), any());
        SimulateRouteRequest request = started();
        assertEquals(TargetType.PATIENT, request.targetType());
        assertEquals(36.82, request.destination().latitude());
        assertEquals(10.17, request.destination().longitude());
        assertEquals(36.80, request.origin().latitude());
        verify(processed).save(any());
    }

    @Test
    @DisplayName("En route: nothing starts when stale, undated, without coordinates or switched off")
    void enRoute_guards() {
        listener.onAmbulanceEnRoute(enRoute(36.82, Instant.now().minusSeconds(61)));
        listener.onAmbulanceEnRoute(enRoute(36.82, null));
        listener.onAmbulanceEnRoute(enRoute(null, Instant.now()));
        ReflectionTestUtils.setField(listener, "autoStartOnDispatch", false);
        listener.onAmbulanceEnRoute(enRoute(36.82, Instant.now()));

        verifyNoInteractions(simulation);
        verify(tracking, never()).startMissionTracking(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("En route: a duplicate event is ignored")
    void enRoute_duplicate() {
        when(processed.existsById("evt-er")).thenReturn(true);

        listener.onAmbulanceEnRoute(enRoute(36.82, Instant.now()));

        verifyNoInteractions(simulation, tracking);
    }

    @Test
    @DisplayName("Transport: stops the patient leg first, then simulates the hospital leg")
    void transport_startsHospitalLeg() {
        transportTracks();

        listener.onPatientTransportStarted(transport(36.79, Instant.now()));

        InOrder order = inOrder(simulation, tracking);
        order.verify(simulation).stopSimulation("1");
        order.verify(tracking).startHospitalTransport(eq("1"), eq("7"), eq("3"), eq("2"), any());
        SimulateRouteRequest request = started();
        assertEquals(TargetType.HOSPITAL, request.targetType());
        assertEquals(36.79, request.destination().latitude());
        assertEquals("2", request.destinationId());
    }

    @Test
    @DisplayName("Transport: no movement without hospital coordinates, when stale or switched off")
    void transport_guards() {
        transportTracks();

        listener.onPatientTransportStarted(transport(null, Instant.now()));
        listener.onPatientTransportStarted(transport(36.79, Instant.now().minusSeconds(61)));
        ReflectionTestUtils.setField(listener, "autoStartOnDispatch", false);
        listener.onPatientTransportStarted(transport(36.79, Instant.now()));

        verify(tracking, times(3)).startHospitalTransport(any(), any(), any(), any(), any());
        verify(simulation, never()).startSimulation(any(), anyLong());
    }

    @Test
    @DisplayName("On site and delivered stop the running simulation")
    void legEnded_stops() {
        listener.onLegEnded(new DispatchEndedEvent("e1", "AmbulanceOnSite", "7", "3", "1", null, Instant.now()));
        listener.onLegEnded(new DispatchEndedEvent("e2", "PatientDelivered", "7", "3", "1", null, Instant.now()));

        verify(simulation, times(2)).stopSimulation("1");
        verify(tracking, times(2)).holdAmbulance("1");
    }

    @Test
    @DisplayName("A late on-site event leaves the hospital leg running")
    void lateOnSite_keepsHospitalLeg() {
        when(tracking.currentLeg("1")).thenReturn(TargetType.HOSPITAL);

        listener.onLegEnded(new DispatchEndedEvent("e1", "AmbulanceOnSite", "7", "3", "1", null, Instant.now()));

        verifyNoInteractions(simulation);
    }

    @Test
    @DisplayName("Completed or cancelled: the simulation stops before the mission is cleared")
    void dispatchEnded_stopsThenClears() {
        when(tracking.ambulancesOnDispatch("7")).thenReturn(List.of("1"));

        listener.onDispatchEnded(new DispatchEndedEvent("e1", "DispatchCancelled", "7", "3", "1", null, Instant.now()));

        InOrder order = inOrder(simulation, tracking);
        order.verify(simulation).stopSimulation("1");
        order.verify(tracking).stopMissionTrackingByDispatch("7");
    }

    @Test
    @DisplayName("Reassignment releases the previous ambulance only")
    void reassignment_releasesPreviousAmbulance() {
        when(tracking.ambulancesOnDispatch("7")).thenReturn(List.of("1"));
        when(tracking.startMissionTracking(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(AmbulanceTracker.builder().ambulanceId("4").build());

        listener.onAmbulanceAssigned(new AmbulanceAssignedEvent("e1", "AmbulanceAssigned", "7", "3", "4", "9", "2",
                36.80, 10.18, 36.82, 10.17, Instant.now()));

        verify(simulation).stopSimulation("1");
        verify(tracking).clearMissionTracking("1");
        verify(simulation, never()).stopSimulation("4");
        verify(tracking, never()).clearMissionTracking("4");
    }

    @Test
    @DisplayName("The JSON published by Dispatch (numeric ids) is read by both start listeners")
    void dispatchJson_isDeserialized() {
        MessageConverter converter = new RabbitMQConfig().rabbitMessageConverter(JsonMapper.builder().build());
        String json = """
                {"eventId":"a","eventType":"AmbulanceEnRoute","occurredAt":"2026-12-28T14:00:00Z","patientId":9,
                 "dispatchId":7,"incidentId":3,"ambulanceId":1,"hospitalId":2,"status":"EN_ROUTE",
                 "ambulanceLatitude":36.8,"ambulanceLongitude":10.18,
                 "destinationLatitude":36.82,"destinationLongitude":10.17}
                """;

        AmbulanceAssignedEvent enRoute = (AmbulanceAssignedEvent) convert(converter, json, AmbulanceAssignedEvent.class);
        PatientTransportStartedEvent transport =
                (PatientTransportStartedEvent) convert(converter, json, PatientTransportStartedEvent.class);

        assertEquals("1", enRoute.ambulanceId());
        assertEquals(Instant.parse("2026-12-28T14:00:00Z"), enRoute.occurredAt());
        assertEquals(36.8, transport.ambulanceLatitude());
    }

    private static Object convert(MessageConverter converter, String json, Class<?> type) {
        MessageProperties properties = new MessageProperties();
        properties.setContentType(MessageProperties.CONTENT_TYPE_JSON);
        properties.setInferredArgumentType(type);
        return converter.fromMessage(new Message(json.getBytes(StandardCharsets.UTF_8), properties));
    }
}
