package tn.esprit.najda.livetrackingservice.messaging.event;

import java.time.Instant;

public record DispatchEndedEvent(
        String eventId,
        String eventType,
        String dispatchId,
        String incidentId,
        String ambulanceId,
        String reason,
        Instant occurredAt
) {}