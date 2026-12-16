package com.najda.hospital_service.event;

import java.time.Instant;

/**
 * Événement publié par le service Incident (clés "incident.cancelled" et "incident.closed").
 * Il ne contient pas d'hospitalId : on retrouve les arrivées par incidentId.
 */
public record IncidentEvent(
        String eventId,
        String eventType,
        Long incidentId,
        Instant occurredAt
) {
}
