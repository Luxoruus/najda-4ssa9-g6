package tn.esprit.najda.livetrackingservice.messaging.event;

import java.time.Instant;

public record IncidentEndedEvent(
        String eventId,
        String eventType,
        String incidentId,
        String reason,
        Instant occurredAt
) {}