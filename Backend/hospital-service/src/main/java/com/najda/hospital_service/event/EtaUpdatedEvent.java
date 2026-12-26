package com.najda.hospital_service.event;

import java.time.Instant;

/**
 * Événement publié par le service Live Tracking (clé "tracking.eta.updated") :
 * nouveau temps d'arrivée estimé, en secondes.
 */
public record EtaUpdatedEvent(
        String eventId,
        String eventType,
        Long incidentId,
        Long hospitalId,
        Integer etaSeconds,
        Instant occurredAt
) {
}
