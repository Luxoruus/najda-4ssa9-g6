package tn.esprit.najda.livetrackingservice.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tn.esprit.najda.livetrackingservice.messaging.event.AmbulanceAssignedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.DispatchEndedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.IncidentEndedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.PatientTransportStartedEvent;
import tn.esprit.najda.livetrackingservice.model.AmbulanceTracker;
import tn.esprit.najda.livetrackingservice.model.Location;
import tn.esprit.najda.livetrackingservice.model.ProcessedEvent;
import tn.esprit.najda.livetrackingservice.repository.ProcessedEventRepository;
import tn.esprit.najda.livetrackingservice.service.TrackingService;

import java.time.Instant;

@Slf4j
@Component
@RequiredArgsConstructor
public class TrackingEventListener {

    private final TrackingService trackingService;
    private final TrackingEventPublisher eventPublisher;
    private final ProcessedEventRepository processedEventRepository;

    @RabbitListener(queues = "${tracking.rabbitmq.queue.dispatch-assigned}")
    public void onAmbulanceAssigned(AmbulanceAssignedEvent event) {
        if (isDuplicate(event.eventId(), "AmbulanceAssigned")) {
            return;
        }

        if (event.ambulanceId() == null || event.ambulanceId().isBlank()) {
            log.warn("Ignoring AmbulanceAssigned event {} with missing ambulanceId", event.eventId());
            return;
        }

        Location origin = toLocation(event.ambulanceLatitude(), event.ambulanceLongitude(), event.occurredAt());
        Location destination = toLocation(event.destinationLatitude(), event.destinationLongitude(), event.occurredAt());
        String destinationId = event.patientId() != null ? event.patientId() : event.hospitalId();

        AmbulanceTracker tracker = trackingService.startMissionTracking(
                event.ambulanceId(),
                event.incidentId(),
                event.dispatchId(),
                destinationId,
                event.hospitalId(),
                origin,
                destination
        );

        if (tracker.getLastEstimatedEtaSeconds() != null) {
            eventPublisher.publishEtaUpdated(tracker);
        }

        markProcessed(event.eventId(), event.eventType() != null ? event.eventType() : "AmbulanceAssigned");
        log.info("Started live tracking for ambulance={} incident={} dispatch={} initialEta={}s",
                event.ambulanceId(), event.incidentId(), event.dispatchId(), tracker.getLastEstimatedEtaSeconds());
    }

    @RabbitListener(queues = "${tracking.rabbitmq.queue.transport-started}")
    public void onPatientTransportStarted(PatientTransportStartedEvent event) {
        String type = event.eventType() != null ? event.eventType() : "PatientTransportStarted";
        if (isDuplicate(event.eventId(), type)) {
            return;
        }

        if ((event.ambulanceId() == null || event.ambulanceId().isBlank())
                && (event.dispatchId() == null || event.dispatchId().isBlank())) {
            log.warn("Ignoring {} event {} with no ambulanceId or dispatchId", type, event.eventId());
            return;
        }

        trackingService.startHospitalTransport(
                event.ambulanceId(),
                event.dispatchId(),
                event.incidentId(),
                event.hospitalId(),
                toLocation(event.destinationLatitude(), event.destinationLongitude(), event.occurredAt())
        );

        markProcessed(event.eventId(), type);
        log.info("Hospital leg started for ambulance={} dispatch={} hospital={}",
                event.ambulanceId(), event.dispatchId(), event.hospitalId());
    }

    @RabbitListener(queues = "${tracking.rabbitmq.queue.dispatch-ended}")
    public void onDispatchEnded(DispatchEndedEvent event) {
        String type = event.eventType() != null ? event.eventType() : "DispatchEnded";
        if (isDuplicate(event.eventId(), type)) {
            return;
        }

        if (event.dispatchId() != null && !event.dispatchId().isBlank()) {
            trackingService.stopMissionTrackingByDispatch(event.dispatchId());
        } else if (event.incidentId() != null && !event.incidentId().isBlank()) {
            trackingService.stopMissionTrackingByIncident(event.incidentId());
        }

        markProcessed(event.eventId(), type);
        log.info("Stopped live tracking after {} for dispatch={} incident={}",
                type, event.dispatchId(), event.incidentId());
    }

    @RabbitListener(queues = "${tracking.rabbitmq.queue.incident-ended}")
    public void onIncidentEnded(IncidentEndedEvent event) {
        String type = event.eventType() != null ? event.eventType() : "IncidentEnded";
        if (isDuplicate(event.eventId(), type)) {
            return;
        }

        if (event.incidentId() != null && !event.incidentId().isBlank()) {
            trackingService.stopMissionTrackingByIncident(event.incidentId());
        }

        markProcessed(event.eventId(), type);
        log.info("Stopped live tracking after {} for incident={}", type, event.incidentId());
    }

    private boolean isDuplicate(String eventId, String eventType) {
        if (eventId == null || eventId.isBlank()) {
            return false;
        }
        if (processedEventRepository.existsById(eventId)) {
            log.info("Skipping duplicate RabbitMQ event: type={} eventId={}", eventType, eventId);
            return true;
        }
        return false;
    }

    private void markProcessed(String eventId, String eventType) {
        if (eventId == null || eventId.isBlank()) {
            return;
        }
        processedEventRepository.save(ProcessedEvent.builder()
                .eventId(eventId)
                .eventType(eventType)
                .processedAt(Instant.now())
                .build());
    }

    private Location toLocation(Double lat, Double lon, Instant timestamp) {
        if (lat == null || lon == null) {
            return null;
        }
        return Location.builder()
                .latitude(lat)
                .longitude(lon)
                .timestamp(timestamp != null ? timestamp : Instant.now())
                .build();
    }
}