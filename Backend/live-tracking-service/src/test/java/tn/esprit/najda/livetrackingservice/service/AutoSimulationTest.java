package tn.esprit.najda.livetrackingservice.service;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import tn.esprit.najda.livetrackingservice.dto.CoordinateDto;
import tn.esprit.najda.livetrackingservice.dto.SimulateRouteRequest;
import tn.esprit.najda.livetrackingservice.dto.TrackingUpdateMessage;
import tn.esprit.najda.livetrackingservice.messaging.TrackingEventPublisher;
import tn.esprit.najda.livetrackingservice.model.AmbulanceTracker;
import tn.esprit.najda.livetrackingservice.model.Location;
import tn.esprit.najda.livetrackingservice.model.Route;
import tn.esprit.najda.livetrackingservice.model.TargetType;
import tn.esprit.najda.livetrackingservice.repository.AmbulanceTrackerRepository;
import tn.esprit.najda.livetrackingservice.repository.LocationHistoryRepository;
import tn.esprit.najda.livetrackingservice.repository.PatientTrackerRepository;
import tn.esprit.najda.livetrackingservice.websocket.LiveTrackingWebSocketHandler;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Automatic legs: the real tracking service and geofence, with storage and the route provider mocked. */
class AutoSimulationTest {

    private static final CoordinateDto ORIGIN = new CoordinateDto(36.8000, 10.1800);
    private static final CoordinateDto DESTINATION = new CoordinateDto(36.8100, 10.1800);

    private final AmbulanceTrackerRepository trackers = mock(AmbulanceTrackerRepository.class);
    private final RouteCalculationService routes = mock(RouteCalculationService.class);
    private final LiveTrackingWebSocketHandler webSocket = mock(LiveTrackingWebSocketHandler.class);
    private final TrackingEventPublisher publisher = mock(TrackingEventPublisher.class);
    private final AtomicReference<AmbulanceTracker> stored = new AtomicReference<>();

    private TrackingService tracking;
    private GpsSimulationService simulation;

    @BeforeEach
    void setUp() {
        tracking = new TrackingService(trackers, mock(PatientTrackerRepository.class),
                mock(LocationHistoryRepository.class), routes, webSocket, mock(MongoTemplate.class), publisher);
        ReflectionTestUtils.setField(tracking, "arrivalRadiusMeters", 50.0);
        ReflectionTestUtils.setField(tracking, "significantEtaChangeSeconds", 60);
        when(trackers.findById("1")).thenAnswer(inv -> Optional.ofNullable(stored.get()));
        when(trackers.save(any())).thenAnswer(inv -> {
            stored.set(inv.getArgument(0));
            return inv.getArgument(0);
        });
        simulation = new GpsSimulationService(routes, tracking);
    }

    @AfterEach
    void tearDown() {
        simulation.shutdown();
    }

    private void routeThrough(double... latitudes) {
        List<Location> path = java.util.Arrays.stream(latitudes)
                .mapToObj(lat -> Location.builder().latitude(lat).longitude(10.1800).build())
                .toList();
        when(routes.generateRoute(any(), any(), any(), any()))
                .thenReturn(Route.builder().routeId("r").pathPoints(path).estimatedTimeInSeconds(90).build());
    }

    private SimulateRouteRequest request(CoordinateDto origin) {
        return new SimulateRouteRequest("1", null, null, origin, DESTINATION, 200L, null, TargetType.PATIENT);
    }

    @Test
    @DisplayName("A route stopping 200 m short still ends on the saved destination and arrives")
    void routeStoppingShort_stillTriggersArrival() {
        routeThrough(36.8000, 36.8050, 36.8082);

        simulation.startSimulation(request(ORIGIN), 0);

        verify(publisher, timeout(3000)).publishAmbulanceArrived(any());
        assertEquals(36.8100, stored.get().getCurrentLocation().getLatitude());
        assertEquals(36.8100, stored.get().getDestinationLocation().getLatitude());
    }

    @Test
    @DisplayName("An ambulance already next to the destination arrives")
    void startingCloseToDestination_triggersArrival() {
        routeThrough();

        simulation.startSimulation(request(new CoordinateDto(36.8099, 10.1800)), 0);

        verify(publisher, timeout(3000)).publishAmbulanceArrived(any());
    }

    @Test
    @DisplayName("The new leg is broadcast at once and nothing moves before the delay")
    void startDelay_broadcastsLegThenWaits() {
        routeThrough(36.8000, 36.8100);

        simulation.startSimulation(request(ORIGIN), 600);

        ArgumentCaptor<TrackingUpdateMessage> message = ArgumentCaptor.forClass(TrackingUpdateMessage.class);
        verify(webSocket).broadcastUpdate(message.capture());
        assertEquals(TargetType.PATIENT, message.getValue().targetType());
        assertEquals(0.0, message.getValue().speed());
        assertEquals(90, message.getValue().estimatedEtaSeconds());
        verify(publisher, after(300).never()).publishPositionUpdated(any());
        verify(publisher, timeout(3000).atLeastOnce()).publishPositionUpdated(any());
    }

    @Test
    @DisplayName("Stopping during the countdown cancels the run")
    void stopDuringDelay_writesNothing() {
        routeThrough(36.8000, 36.8100);
        simulation.startSimulation(request(ORIGIN), 400);

        assertTrue(simulation.stopSimulation("1"));

        verify(publisher, after(700).never()).publishPositionUpdated(any());
        assertFalse(simulation.stopSimulation("1"));
    }

    @Test
    @DisplayName("Origin: tracked position, else the one from Dispatch, else Tunis")
    void resolveOrigin_fallsBackInOrder() {
        Location reported = Location.builder().latitude(36.9).longitude(10.3).build();

        assertEquals(36.9, tracking.resolveOrigin("1", reported).getLatitude());
        assertEquals(36.8065, tracking.resolveOrigin("1", null).getLatitude());
        assertEquals(10.1815, tracking.resolveOrigin("1", null).getLongitude());

        stored.set(AmbulanceTracker.builder().ambulanceId("1")
                .currentLocation(Location.builder().latitude(36.7).longitude(10.1).build()).build());
        assertEquals(36.7, tracking.resolveOrigin("1", reported).getLatitude());
    }

    @Test
    @DisplayName("Holding an ambulance zeroes its speed and tells the views once")
    void holdAmbulance_zeroesSpeed() {
        stored.set(AmbulanceTracker.builder().ambulanceId("1").speed(15).build());

        tracking.holdAmbulance("1");
        tracking.holdAmbulance("1");

        assertEquals(0.0, stored.get().getSpeed());
        verify(webSocket, times(1)).broadcastUpdate(any());
    }
}
