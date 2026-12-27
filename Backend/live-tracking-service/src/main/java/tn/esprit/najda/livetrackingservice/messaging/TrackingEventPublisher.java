package tn.esprit.najda.livetrackingservice.messaging;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tn.esprit.najda.livetrackingservice.messaging.event.AmbulanceArrivedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.EtaUpdatedEvent;
import tn.esprit.najda.livetrackingservice.messaging.event.PositionUpdatedEvent;
import tn.esprit.najda.livetrackingservice.model.AmbulanceTracker;
import tn.esprit.najda.livetrackingservice.model.TargetType;

import java.time.Instant;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
public class TrackingEventPublisher {

    private final RabbitTemplate rabbitTemplate;

    @Value("${tracking.rabbitmq.exchange.tracking}")
    private String trackingExchange;

    @Value("${tracking.rabbitmq.routing-key.position-updated}")
    private String positionUpdatedKey;

    @Value("${tracking.rabbitmq.routing-key.eta-updated}")
    private String etaUpdatedKey;

    @Value("${tracking.rabbitmq.routing-key.ambulance-arrived}")
    private String ambulanceArrivedKey;

    public void publishPositionUpdated(AmbulanceTracker tracker) {
        if (tracker.getCurrentLocation() == null) {
            return;
        }
        Instant now = tracker.getLastUpdatedAt() != null ? tracker.getLastUpdatedAt() : Instant.now();
        PositionUpdatedEvent event = new PositionUpdatedEvent(
                UUID.randomUUID().toString(),
                "PositionUpdated",
                tracker.getAmbulanceId(),
                tracker.getActiveIncidentId(),
                tracker.getActiveDispatchId(),
                tracker.getCurrentLocation().getLatitude(),
                tracker.getCurrentLocation().getLongitude(),
                tracker.getSpeed(),
                tracker.getHeading(),
                now
        );
        sendSafely(positionUpdatedKey, event);
    }

    public void publishEtaUpdated(AmbulanceTracker tracker) {
        if (tracker.getLastEstimatedEtaSeconds() == null) {
            return;
        }
        Instant now = Instant.now();
        int etaSeconds = tracker.getLastEstimatedEtaSeconds();
        EtaUpdatedEvent event = new EtaUpdatedEvent(
                UUID.randomUUID().toString(),
                "EtaUpdated",
                tracker.getAmbulanceId(),
                tracker.getActiveIncidentId(),
                tracker.getActiveDispatchId(),
                tracker.getHospitalId(),
                etaSeconds,
                now.plusSeconds(etaSeconds),
                now
        );
        sendSafely(etaUpdatedKey, event);
    }

    public void publishAmbulanceArrived(AmbulanceTracker tracker) {
        if (tracker.getCurrentLocation() == null) {
            return;
        }
        Instant now = tracker.getLastUpdatedAt() != null ? tracker.getLastUpdatedAt() : Instant.now();
        AmbulanceArrivedEvent event = new AmbulanceArrivedEvent(
                UUID.randomUUID().toString(),
                "AmbulanceArrived",
                tracker.getAmbulanceId(),
                tracker.getActiveIncidentId(),
                tracker.getActiveDispatchId(),
                tracker.getDestinationId(),
                (tracker.getTargetType() != null ? tracker.getTargetType() : TargetType.PATIENT).name(),
                tracker.getCurrentLocation().getLatitude(),
                tracker.getCurrentLocation().getLongitude(),
                now
        );
        sendSafely(ambulanceArrivedKey, event);
    }

    private void sendSafely(String routingKey, Record event) {
        try {
            rabbitTemplate.convertAndSend(trackingExchange, routingKey, event);
            log.debug("Published {} to {}:{}", event.getClass().getSimpleName(), trackingExchange, routingKey);
        } catch (AmqpException ex) {
            log.warn("Failed to publish {} to {} ({}): {}",
                    event.getClass().getSimpleName(), trackingExchange, routingKey, ex.getMessage());
        }
    }
}