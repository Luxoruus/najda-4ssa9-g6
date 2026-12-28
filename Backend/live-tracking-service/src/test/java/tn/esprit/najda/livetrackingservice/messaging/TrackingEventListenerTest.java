package tn.esprit.najda.livetrackingservice.messaging;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tn.esprit.najda.livetrackingservice.messaging.event.AmbulanceAssignedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.IncidentEndedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.PatientTransportStartedEvent;
import tn.esprit.najda.livetrackingservice.model.Location;
import tn.esprit.najda.livetrackingservice.model.AmbulanceTracker;
import tn.esprit.najda.livetrackingservice.model.ProcessedEvent;
import tn.esprit.najda.livetrackingservice.repository.ProcessedEventRepository;
import tn.esprit.najda.livetrackingservice.service.GpsSimulationService;
import tn.esprit.najda.livetrackingservice.service.TrackingService;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TrackingEventListenerTest {

    @Mock
    private TrackingService trackingService;
    @Mock
    private TrackingEventPublisher eventPublisher;
    @Mock
    private ProcessedEventRepository processedEventRepository;
    @Mock
    private GpsSimulationService simulationService;

    @InjectMocks
    private TrackingEventListener listener;

    @Test
    void onAmbulanceAssigned_startsTrackingPublishesEtaAndMarksProcessed() {
        AmbulanceAssignedEvent event = new AmbulanceAssignedEvent(
                "evt-100", "AmbulanceAssigned", "disp-1", "inc-1", "amb-1",
                "pat-1", "hosp-1", 36.8529, 10.3233, 36.8442, 10.3208, Instant.now()
        );
        AmbulanceTracker tracker = AmbulanceTracker.builder()
                .ambulanceId("amb-1")
                .activeIncidentId("inc-1")
                .lastEstimatedEtaSeconds(180)
                .build();

        when(processedEventRepository.existsById("evt-100")).thenReturn(false);
        when(trackingService.startMissionTracking(any(), any(), any(), any(), any(), any(), any()))
                .thenReturn(tracker);

        listener.onAmbulanceAssigned(event);

        verify(trackingService).startMissionTracking(
                eq("amb-1"), eq("inc-1"), eq("disp-1"), eq("pat-1"), eq("hosp-1"), any(), any()
        );
        verify(eventPublisher).publishEtaUpdated(tracker);
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void onAmbulanceAssigned_duplicateEventIdIsIgnored() {
        AmbulanceAssignedEvent event = new AmbulanceAssignedEvent(
                "evt-dup", "AmbulanceAssigned", "disp-1", "inc-1", "amb-1",
                "pat-1", "hosp-1", 36.8529, 10.3233, 36.8442, 10.3208, Instant.now()
        );
        when(processedEventRepository.existsById("evt-dup")).thenReturn(true);

        listener.onAmbulanceAssigned(event);

        verifyNoInteractions(trackingService);
        verifyNoInteractions(eventPublisher);
        verify(processedEventRepository, never()).save(any());
    }

    @Test
    void onIncidentEnded_stopsTrackingAndMarksProcessed() {
        IncidentEndedEvent event = new IncidentEndedEvent(
                "evt-close-1", "IncidentClosed", "inc-1", "Patient admitted", Instant.now()
        );
        when(processedEventRepository.existsById("evt-close-1")).thenReturn(false);

        listener.onIncidentEnded(event);

        verify(trackingService).stopMissionTrackingByIncident("inc-1");
        verify(processedEventRepository).save(any(ProcessedEvent.class));
    }

    @Test
    void onPatientTransportStarted_retargetsOnceAndMarksProcessed() {
        PatientTransportStartedEvent event = new PatientTransportStartedEvent(
                "evt-t1", "PatientTransportStarted", "7", "3", "1", "2", 36.81, 10.17, 36.80, 10.18, Instant.now()
        );
        when(processedEventRepository.existsById("evt-t1")).thenReturn(false, true);

        listener.onPatientTransportStarted(event);
        listener.onPatientTransportStarted(event);

        ArgumentCaptor<Location> hospital = ArgumentCaptor.forClass(Location.class);
        verify(trackingService, times(1))
                .startHospitalTransport(eq("1"), eq("7"), eq("3"), eq("2"), hospital.capture());
        assertEquals(36.80, hospital.getValue().getLatitude());
        assertEquals(10.18, hospital.getValue().getLongitude());
        verify(processedEventRepository, times(1)).save(any(ProcessedEvent.class));
    }
}
