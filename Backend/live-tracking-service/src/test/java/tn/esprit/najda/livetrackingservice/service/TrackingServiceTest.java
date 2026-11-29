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
import tn.esprit.najda.livetrackingservice.repository.AmbulanceTrackerRepository;
import tn.esprit.najda.livetrackingservice.repository.LocationHistoryRepository;
import tn.esprit.najda.livetrackingservice.repository.PatientTrackerRepository;
import tn.esprit.najda.livetrackingservice.websocket.LiveTrackingWebSocketHandler;

import java.time.Instant;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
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
        verify(eventPublisher).publishPositionUpdated(any(AmbulanceTracker.class));
        verify(eventPublisher).publishAmbulanceArrived(any(AmbulanceTracker.class));
        verify(eventPublisher, never()).publishEtaUpdated(any(AmbulanceTracker.class));

        ArgumentCaptor<TrackingUpdateMessage> wsCaptor = ArgumentCaptor.forClass(TrackingUpdateMessage.class);
        verify(webSocketHandler).broadcastUpdate(wsCaptor.capture());
        assertEquals("ARRIVED", wsCaptor.getValue().messageType());
        assertTrue(wsCaptor.getValue().arrived());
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
}