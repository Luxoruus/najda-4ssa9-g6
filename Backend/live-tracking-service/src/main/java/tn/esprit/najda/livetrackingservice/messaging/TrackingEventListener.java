package tn.esprit.najda.livetrackingservice.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.esprit.najda.livetrackingservice.dto.CoordinateDto;
import tn.esprit.najda.livetrackingservice.dto.SimulateRouteRequest;
import tn.esprit.najda.livetrackingservice.messaging.event.AmbulanceAssignedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.DispatchEndedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.IncidentEndedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.PatientTransportStartedEvent;
import tn.esprit.najda.livetrackingservice.model.AmbulanceTracker;
import tn.esprit.najda.livetrackingservice.model.Location;
import tn.esprit.najda.livetrackingservice.model.ProcessedEvent;
import tn.esprit.najda.livetrackingservice.model.TargetType;
import tn.esprit.najda.livetrackingservice.repository.ProcessedEventRepository;
import tn.esprit.najda.livetrackingservice.service.GpsSimulationService;
import tn.esprit.najda.livetrackingservice.service.TrackingService;

import java.time.Duration;
import java.time.Instant;

/**
 * Mission events from Dispatch. The handlers are synchronized: they come from several queues and
 * a leg must not be started while another event is stopping it.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TrackingEventListener {

    /** Older events (queued during an outage) still update the mission but start no movement. */
    private static final Duration MAX_EVENT_AGE = Duration.ofSeconds(60);

    private final TrackingService trackingService;
    private final TrackingEventPublisher eventPublisher;
    private final ProcessedEventRepository processedEventRepository;
    private final GpsSimulationService simulationService;

    @Value("${tracking.simulator.auto-start-on-dispatch:true}")
    private boolean autoStartOnDispatch = true;

    @Value("${tracking.simulator.start-delay-ms:5000}")
    private long startDelayMs = 5000;

    @RabbitListener(queues = "${tracking.rabbitmq.queue.dispatch-assigned}")
    public synchronized void onAmbulanceAssigned(AmbulanceAssignedEvent event) {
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

        if (hasText(event.dispatchId())) {
            // reassignment: the ambulance that had this mission is released
            trackingService.ambulancesOnDispatch(event.dispatchId()).stream()
                    .filter(previous -> !previous.equals(event.ambulanceId()))
                    .forEach(previous -> {
                        simulationService.stopSimulation(previous);
                        trackingService.clearMissionTracking(previous);
                    });
        }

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

    /** Leg 1: the paramedic set off towards the patient. */
    @RabbitListener(queues = "${tracking.rabbitmq.queue.ambulance-enroute}")
    public synchronized void onAmbulanceEnRoute(AmbulanceAssignedEvent event) {
        if (isDuplicate(event.eventId(), "AmbulanceEnRoute")) {
            return;
        }
        if (!hasText(event.ambulanceId())) {
            log.warn("Ignoring AmbulanceEnRoute event {} with missing ambulanceId", event.eventId());
            return;
        }

        Location destination = toLocation(event.destinationLatitude(), event.destinationLongitude(), null);
        if (canAutoStart(event.ambulanceId(), event.occurredAt())) {
            if (destination == null) {
                log.warn("No patient coordinates for dispatch={}: no simulated movement", event.dispatchId());
            } else {
                Location origin = trackingService.resolveOrigin(event.ambulanceId(),
                        toLocation(event.ambulanceLatitude(), event.ambulanceLongitude(), event.occurredAt()));
                trackingService.startMissionTracking(
                        event.ambulanceId(),
                        event.incidentId(),
                        event.dispatchId(),
                        event.patientId(),
                        event.hospitalId(),
                        origin,
                        destination
                );
                simulate(event.ambulanceId(), event.incidentId(), event.patientId(),
                        TargetType.PATIENT, origin, destination);
            }
        }

        markProcessed(event.eventId(), "AmbulanceEnRoute");
    }

    /** The paramedic reached the patient or the hospital, possibly declared by hand mid-way. */
    @RabbitListener(queues = "${tracking.rabbitmq.queue.leg-ended}")
    public synchronized void onLegEnded(DispatchEndedEvent event) {
        String type = event.eventType() != null ? event.eventType() : "LegEnded";
        if (isDuplicate(event.eventId(), type)) {
            return;
        }

        String ambulanceId = event.ambulanceId();
        // a late "on site" must not stop the hospital leg that already started
        boolean outdated = "AmbulanceOnSite".equals(type) && hasText(ambulanceId)
                && trackingService.currentLeg(ambulanceId) == TargetType.HOSPITAL;
        if (hasText(ambulanceId) && !outdated) {
            simulationService.stopSimulation(ambulanceId);
            trackingService.holdAmbulance(ambulanceId);
        }

        markProcessed(event.eventId(), type);
    }

    @RabbitListener(queues = "${tracking.rabbitmq.queue.transport-started}")
    public synchronized void onPatientTransportStarted(PatientTransportStartedEvent event) {
        String type = event.eventType() != null ? event.eventType() : "PatientTransportStarted";
        if (isDuplicate(event.eventId(), type)) {
            return;
        }

        if ((event.ambulanceId() == null || event.ambulanceId().isBlank())
                && (event.dispatchId() == null || event.dispatchId().isBlank())) {
            log.warn("Ignoring {} event {} with no ambulanceId or dispatchId", type, event.eventId());
            return;
        }

        // the patient leg must not keep writing positions against the new destination
        if (hasText(event.ambulanceId())) {
            simulationService.stopSimulation(event.ambulanceId());
        } else {
            trackingService.ambulancesOnDispatch(event.dispatchId()).forEach(simulationService::stopSimulation);
        }

        Location hospital = toLocation(
                event.destinationLatitude(), event.destinationLongitude(), event.occurredAt());
        AmbulanceTracker tracker = trackingService.startHospitalTransport(
                event.ambulanceId(),
                event.dispatchId(),
                event.incidentId(),
                event.hospitalId(),
                hospital
        );

        if (tracker != null && canAutoStart(tracker.getAmbulanceId(), event.occurredAt())) {
            if (hospital == null) {
                log.warn("No hospital coordinates for dispatch={}: no simulated movement", event.dispatchId());
            } else {
                Location origin = trackingService.resolveOrigin(tracker.getAmbulanceId(),
                        toLocation(event.ambulanceLatitude(), event.ambulanceLongitude(), event.occurredAt()));
                simulate(tracker.getAmbulanceId(), tracker.getActiveIncidentId(), event.hospitalId(),
                        TargetType.HOSPITAL, origin, hospital);
            }
        }

        markProcessed(event.eventId(), type);
        log.info("Hospital leg started for ambulance={} dispatch={} hospital={}",
                event.ambulanceId(), event.dispatchId(), event.hospitalId());
    }

    @RabbitListener(queues = "${tracking.rabbitmq.queue.dispatch-ended}")
    public synchronized void onDispatchEnded(DispatchEndedEvent event) {
        String type = event.eventType() != null ? event.eventType() : "DispatchEnded";
        if (isDuplicate(event.eventId(), type)) {
            return;
        }

        if (hasText(event.dispatchId())) {
            trackingService.ambulancesOnDispatch(event.dispatchId()).forEach(simulationService::stopSimulation);
            trackingService.stopMissionTrackingByDispatch(event.dispatchId());
        } else if (hasText(event.incidentId())) {
            stopIncident(event.incidentId());
        }

        markProcessed(event.eventId(), type);
        log.info("Stopped live tracking after {} for dispatch={} incident={}",
                type, event.dispatchId(), event.incidentId());
    }

    @RabbitListener(queues = "${tracking.rabbitmq.queue.incident-ended}")
    public synchronized void onIncidentEnded(IncidentEndedEvent event) {
        String type = event.eventType() != null ? event.eventType() : "IncidentEnded";
        if (isDuplicate(event.eventId(), type)) {
            return;
        }

        if (hasText(event.incidentId())) {
            stopIncident(event.incidentId());
        }

        markProcessed(event.eventId(), type);
        log.info("Stopped live tracking after {} for incident={}", type, event.incidentId());
    }

    private void stopIncident(String incidentId) {
        trackingService.ambulanceOnIncident(incidentId).ifPresent(simulationService::stopSimulation);
        trackingService.stopMissionTrackingByIncident(incidentId);
    }

    private boolean canAutoStart(String ambulanceId, Instant occurredAt) {
        if (!autoStartOnDispatch) {
            return false;
        }
        if (occurredAt == null || Duration.between(occurredAt, Instant.now()).compareTo(MAX_EVENT_AGE) > 0) {
            log.info("Event too old to start a simulation for ambulance={} (occurredAt={})", ambulanceId, occurredAt);
            return false;
        }
        return true;
    }

    private void simulate(String ambulanceId, String incidentId, String destinationId, TargetType leg,
                          Location origin, Location destination) {
        simulationService.startSimulation(new SimulateRouteRequest(
                ambulanceId,
                incidentId,
                destinationId,
                new CoordinateDto(origin.getLatitude(), origin.getLongitude()),
                new CoordinateDto(destination.getLatitude(), destination.getLongitude()),
                null,
                null,
                leg
        ), startDelayMs);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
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