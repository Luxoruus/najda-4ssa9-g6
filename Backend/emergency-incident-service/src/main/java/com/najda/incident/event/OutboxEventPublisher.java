package com.najda.incident.event;

import com.najda.incident.config.RabbitConfig;
import com.najda.incident.entity.Incident;
import com.najda.incident.entity.OutboxEvent;
import com.najda.incident.entity.Alert;
import com.najda.incident.entity.enums.AlertSource;
import com.najda.incident.entity.enums.Priority;
import com.najda.incident.repository.AlertRepository;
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
    private final AlertRepository alertRepository;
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
        AlertSource source = incident.getAlertId() == null ? null
                : alertRepository.findById(incident.getAlertId()).map(Alert::getSource).orElse(null);
        IncidentEvent event = new IncidentEvent(
                UUID.randomUUID().toString(), eventType, incident.getId(), incident.getPatientId(),
                incident.getLatitude(), incident.getLongitude(), null,
                severity(incident.getPriority()), requiredType(incident.getPriority()), specialty(source),
                incident.getReason(), Instant.now());

        OutboxEvent outbox = new OutboxEvent();
        outbox.setEventId(event.eventId());
        outbox.setEventType(eventType);
        outbox.setRoutingKey(routingKey);
        outbox.setPayload(jsonMapper.writeValueAsString(event));
        outbox.setCreatedAt(event.occurredAt());
        outboxRepository.save(outbox);
    }

    /** Dispatch accepte MEDIUM, HIGH ou CRITICAL (SeverityLevel) : LOW est envoye comme MEDIUM. */
    private static String severity(Priority priority) {
        return priority == Priority.LOW ? Priority.MEDIUM.name() : priority.name();
    }

    private static String requiredType(Priority priority) {
        return priority == Priority.CRITICAL ? "MEDICALIZED" : "BASIC";
    }

    /** Specialite utilisee par Dispatch pour demander l'hopital le plus proche (null = choix par defaut). */
    private static String specialty(AlertSource source) {
        if (source == null) return null;
        return switch (source) {
            case FALL -> "TRAUMA";
            case VITAL_SIGN -> "CARDIOLOGY";
            default -> null;
        };
    }
}
