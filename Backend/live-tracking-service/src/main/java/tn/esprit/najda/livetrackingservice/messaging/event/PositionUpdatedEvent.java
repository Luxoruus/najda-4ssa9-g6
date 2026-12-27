package tn.esprit.najda.livetrackingservice.messaging.event;

import java.time.Instant;

public record PositionUpdatedEvent(
        String eventId,
        String eventType,
        String ambulanceId,
        String incidentId,
        String dispatchId,
        double latitude,
        double longitude,
        double speed,
        double heading,
        Instant occurredAt
) {}