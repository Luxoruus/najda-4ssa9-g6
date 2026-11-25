package com.najda.incident.event;

import com.najda.incident.config.RabbitConfig;
import com.najda.incident.entity.Incident;
import com.najda.incident.entity.OutboxEvent;
import com.najda.incident.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.Instant;
import java.util.UUID;

/**
 * Enregistre un evenement dans l'outbox, dans la transaction de l'appelant (MANDATORY).
 * L'envoi vers RabbitMQ est fait ensuite par OutboxRelay.
 */
@Component
@RequiredArgsConstructor
public class OutboxEventPublisher {

    private final OutboxEventRepository outboxRepository;
    private final JsonMapper jsonMapper;

    @Transactional(propagation = Propagation.MANDATORY)
    public void incidentCreated(Incident incident) {
        save("IncidentCreated", RabbitConfig.INCIDENT_CREATED_KEY, incident);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void incidentCancelled(Incident incident) {
        save("IncidentCancelled", RabbitConfig.INCIDENT_CANCELLED_KEY, incident);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public void incidentClosed(Incident incident) {
        save("IncidentClosed", RabbitConfig.INCIDENT_CLOSED_KEY, incident);
    }

    private void save(String eventType, String routingKey, Incident incident) {
        IncidentEvent event = new IncidentEvent(
                UUID.randomUUID().toString(), eventType, incident.getId(), incident.getPatientId(),
                incident.getPriority().name(), incident.getReason(),
                incident.getLatitude(), incident.getLongitude(), null, Instant.now());

        OutboxEvent outbox = new OutboxEvent();
        outbox.setEventId(event.eventId());
        outbox.setEventType(eventType);
        outbox.setRoutingKey(routingKey);
        outbox.setPayload(jsonMapper.writeValueAsString(event));
        outbox.setCreatedAt(event.occurredAt());
        outboxRepository.save(outbox);
    }
}
