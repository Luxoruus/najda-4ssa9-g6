package tn.esprit.najda.livetrackingservice.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import tn.esprit.najda.livetrackingservice.dto.AmbulanceLocationResponse;
import tn.esprit.najda.livetrackingservice.dto.TrackingUpdateMessage;
import tn.esprit.najda.livetrackingservice.dto.UpdateAmbulanceLocationRequest;
import tn.esprit.najda.livetrackingservice.messaging.TrackingEventPublisher;
import tn.esprit.najda.livetrackingservice.model.AmbulanceTracker;
import tn.esprit.najda.livetrackingservice.model.Location;
import tn.esprit.najda.livetrackingservice.model.Route;
import tn.esprit.najda.livetrackingservice.model.TargetType;
import tn.esprit.najda.livetrackingservice.repository.AmbulanceTrackerRepository;
import tn.esprit.najda.livetrackingservice.repository.LocationHistoryRepository;
import tn.esprit.najda.livetrackingservice.repository.PatientTrackerRepository;
import tn.esprit.najda.livetrackingservice.websocket.LiveTrackingWebSocketHandler;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrackingServiceTest {

    @Mock
    private AmbulanceTrackerRepository ambulanceTrackerRepository;
    @Mock
    private PatientTrackerRepository patientTrackerRepository;
    @Mock
    private LocationHistoryRepository locationHistoryRepository;
    @Mock
    private RouteCalculationService routeCalculationService;
    @Mock
    private LiveTrackingWebSocketHandler webSocketHandler;
    @Mock
    private MongoTemplate mongoTemplate;
    @Mock
    private TrackingEventPublisher eventPublisher;

    @InjectMocks
    private TrackingService trackingService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(trackingService, "arrivalRadiusMeters", 50.0);
        ReflectionTestUtils.setField(trackingService, "significantEtaChangeSeconds", 60);
    }

    @Test
    void updateAmbulanceLocation_withinGeofence_triggersArrivalOnce() {
        Location destination = Location.builder().latitude(36.8442).longitude(10.3208).build();
        AmbulanceTracker existing = AmbulanceTracker.builder()
                .ambulanceId("amb-001")
                .activeIncidentId("inc-101")
                .activeDispatchId("disp-101")
                .destinationId("patient-42")
                .destinationLocation(destination)
                .lastEstimatedEtaSeconds(120)
                .trackingActive(true)
                .arrivalNotified(false)
                .build();

        when(ambulanceTrackerRepository.findById("amb-001")).thenReturn(Optional.of(existing));
        when(ambulanceTrackerRepository.save(any(AmbulanceTracker.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        // 15 meters from destination -> inside 50m geofence
        UpdateAmbulanceLocationRequest req = new UpdateAmbulanceLocationRequest(
                36.8443, 10.3208, 0.0, 180.0, Instant.now()
        );

        AmbulanceLocationResponse response = trackingService.updateAmbulanceLocation("amb-001", req);

        assertEquals(0, response.estimatedEtaSeconds());
        assertTrue(response.arrivalNotified());
        assertEquals(36.8442, response.destinationLatitude());
        assertEquals(10.3208, response.destinationLongitude());
        verify(eventPublisher).publishPositionUpdated(any(AmbulanceTracker.class));
        verify(eventPublisher).publishAmbulanceArrived(any(AmbulanceTracker.class));
        verify(eventPublisher, never()).publishEtaUpdated(any(AmbulanceTracker.class));

        ArgumentCaptor<TrackingUpdateMessage> wsCaptor = ArgumentCaptor.forClass(TrackingUpdateMessage.class);
        verify(webSocketHandler).broadcastUpdate(wsCaptor.capture());
        assertEquals("ARRIVED", wsCaptor.getValue().messageType());
        assertTrue(wsCaptor.getValue().arrived());
        assertTrue(wsCaptor.getValue().arrivalNotified());
    }

    @Test
    void updateAmbulanceLocation_largeEtaDelta_publishesEtaUpdated() {
        Location destination = Location.builder().latitude(36.8065).longitude(10.1815).build();
        AmbulanceTracker existing = AmbulanceTracker.builder()
                .ambulanceId("amb-002")
                .activeIncidentId("inc-202")
                .destinationLocation(destination)
                .lastEstimatedEtaSeconds(100) // old ETA was 100s; actual is much higher (~1100s)
                .trackingActive(true)
                .arrivalNotified(false)
                .build();

        when(ambulanceTrackerRepository.findById("amb-002")).thenReturn(Optional.of(existing));
        when(ambulanceTrackerRepository.save(any(AmbulanceTracker.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        UpdateAmbulanceLocationRequest req = new UpdateAmbulanceLocationRequest(
                36.8529, 10.3233, 12.5, 250.0, Instant.now()
        );

        trackingService.updateAmbulanceLocation("amb-002", req);

        verify(eventPublisher).publishPositionUpdated(any(AmbulanceTracker.class));
        verify(eventPublisher).publishEtaUpdated(any(AmbulanceTracker.class));
        verify(eventPublisher, never()).publishAmbulanceArrived(any(AmbulanceTracker.class));

        ArgumentCaptor<TrackingUpdateMessage> wsCaptor = ArgumentCaptor.forClass(TrackingUpdateMessage.class);
        verify(webSocketHandler).broadcastUpdate(wsCaptor.capture());
        assertEquals("ETA_UPDATED", wsCaptor.getValue().messageType());
    }

    @Test
    void startHospitalTransport_retargetsResetsArrivalAndPublishesEta() {
        AmbulanceTracker existing = patientLegTracker();
        existing.updateLocation(Location.builder().latitude(36.8442).longitude(10.3208).build());
        existing.setArrivalNotified(true);
        Location hospital = Location.builder().latitude(36.8065).longitude(10.1815).build();

        when(ambulanceTrackerRepository.findById("1")).thenReturn(Optional.of(existing));
        when(ambulanceTrackerRepository.save(any(AmbulanceTracker.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(routeCalculationService.generateRoute(any(), eq(hospital), eq("3"), eq("1")))
                .thenReturn(Route.builder().routeId("r-2").estimatedTimeInSeconds(600).build());

        trackingService.startHospitalTransport("1", "7", "3", "2", hospital);

        assertEquals(TargetType.HOSPITAL, existing.getTargetType());
        assertEquals("2", existing.getDestinationId());
        assertEquals("2", existing.getHospitalId());
        assertEquals(hospital, existing.getDestinationLocation());
        assertFalse(existing.isArrivalNotified());
        assertEquals("r-2", existing.getCurrentRouteId());
        assertEquals(600, existing.getLastEstimatedEtaSeconds());
        verify(eventPublisher).publishEtaUpdated(existing);

        TrackingUpdateMessage message = broadcastMessage();
        assertEquals(TargetType.HOSPITAL, message.targetType());
        assertEquals(36.8065, message.destinationLatitude());
        assertEquals(10.1815, message.destinationLongitude());
        assertFalse(message.arrivalNotified());
    }

    @Test
    void startHospitalTransport_withoutPositionOrCoordinates_dropsPatientDestination() {
        AmbulanceTracker existing = patientLegTracker();
        when(ambulanceTrackerRepository.findById("1")).thenReturn(Optional.of(existing));
        when(ambulanceTrackerRepository.save(any(AmbulanceTracker.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        trackingService.startHospitalTransport("1", "7", "3", "2", null);

        assertNull(existing.getDestinationLocation());
        assertNull(existing.getLastEstimatedEtaSeconds());
        verifyNoInteractions(routeCalculationService);

        TrackingUpdateMessage message = broadcastMessage();
        assertEquals(TargetType.HOSPITAL, message.targetType());
        assertNull(message.destinationLatitude());
        assertNull(message.destinationLongitude());
        assertFalse(message.arrivalNotified());
    }

    @Test
    void startMissionTracking_setsPatientLeg() {
        when(ambulanceTrackerRepository.findById("1")).thenReturn(Optional.empty());
        when(ambulanceTrackerRepository.save(any(AmbulanceTracker.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AmbulanceTracker tracker = trackingService.startMissionTracking(
                "1", "3", "7", "42", "2", null, null);

        assertEquals(TargetType.PATIENT, tracker.getTargetType());
    }

    @Test
    void startSimulatedTracking_preservesActiveMissionIds() {
        AmbulanceTracker existing = patientLegTracker();
        existing.setTargetType(TargetType.HOSPITAL);
        existing.setDestinationId("2");
        when(ambulanceTrackerRepository.findById("1")).thenReturn(Optional.of(existing));
        when(ambulanceTrackerRepository.save(any(AmbulanceTracker.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        AmbulanceTracker tracker = trackingService.startSimulatedTracking("1", null, null, null, null, null);

        assertEquals("3", tracker.getActiveIncidentId());
        assertEquals("7", tracker.getActiveDispatchId());
        assertEquals("2", tracker.getHospitalId());
        assertEquals("2", tracker.getDestinationId());
        assertEquals(TargetType.HOSPITAL, tracker.getTargetType());
    }

    @Test
    void startSimulatedTracking_requestedHospitalLeg_replacesPatientDestinationId() {
        AmbulanceTracker existing = patientLegTracker();
        AmbulanceTracker tracker = simulate(existing, null, TargetType.HOSPITAL);

        assertEquals(TargetType.HOSPITAL, tracker.getTargetType());
        assertEquals("2", tracker.getDestinationId());
        assertEquals("7", tracker.getActiveDispatchId());
    }

    @Test
    void startSimulatedTracking_backToPatientLeg_dropsHospitalDestinationId() {
        AmbulanceTracker existing = patientLegTracker();
        existing.setTargetType(TargetType.HOSPITAL);
        existing.setDestinationId("2");
        AmbulanceTracker tracker = simulate(existing, null, TargetType.PATIENT);

        assertEquals(TargetType.PATIENT, tracker.getTargetType());
        assertNull(tracker.getDestinationId());
    }

    @Test
    void startSimulatedTracking_newMissionDefaultsToPatientLeg() {
        AmbulanceTracker idle = AmbulanceTracker.builder().ambulanceId("1").targetType(TargetType.HOSPITAL).build();

        assertEquals(TargetType.PATIENT, simulate(idle, "42", null).getTargetType());
    }

    @Test
    void startSimulatedTracking_newMissionAcceptsHospitalLeg() {
        AmbulanceTracker idle = AmbulanceTracker.builder().ambulanceId("1").build();

        assertEquals(TargetType.HOSPITAL, simulate(idle, null, TargetType.HOSPITAL).getTargetType());
    }

    @Test
    void getAmbulanceLocation_exposesLegDestinationAndArrivalState() {
        AmbulanceTracker existing = patientLegTracker();
        existing.setArrivalNotified(true);
        when(ambulanceTrackerRepository.findById("1")).thenReturn(Optional.of(existing));

        AmbulanceLocationResponse response = trackingService.getAmbulanceLocation("1");

        assertEquals(TargetType.PATIENT, response.targetType());
        assertEquals(36.8442, response.destinationLatitude());
        assertEquals(10.3208, response.destinationLongitude());
        assertTrue(response.arrivalNotified());
    }

    @Test
    void getAmbulanceLocation_withoutGpsFix_returnsNullCoordinates() {
        when(ambulanceTrackerRepository.findById("1")).thenReturn(Optional.of(patientLegTracker()));

        AmbulanceLocationResponse response = trackingService.getAmbulanceLocation("1");

        assertNull(response.latitude());
        assertNull(response.longitude());
        assertEquals("7", response.activeDispatchId());
    }

    private AmbulanceTracker simulate(AmbulanceTracker existing, String destinationId, TargetType targetType) {
        when(ambulanceTrackerRepository.findById("1")).thenReturn(Optional.of(existing));
        when(ambulanceTrackerRepository.save(any(AmbulanceTracker.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        return trackingService.startSimulatedTracking("1", null, destinationId, targetType, null, null);
    }

    private TrackingUpdateMessage broadcastMessage() {
        ArgumentCaptor<TrackingUpdateMessage> captor = ArgumentCaptor.forClass(TrackingUpdateMessage.class);
        verify(webSocketHandler).broadcastUpdate(captor.capture());
        return captor.getValue();
    }

    private AmbulanceTracker patientLegTracker() {
        return AmbulanceTracker.builder()
                .ambulanceId("1")
                .activeIncidentId("3")
                .activeDispatchId("7")
                .hospitalId("2")
                .destinationId("42")
                .destinationLocation(Location.builder().latitude(36.8442).longitude(10.3208).build())
                .targetType(TargetType.PATIENT)
                .trackingActive(true)
                .build();
    }
}
