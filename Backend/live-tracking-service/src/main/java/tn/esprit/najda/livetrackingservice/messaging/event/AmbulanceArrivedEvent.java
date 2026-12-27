package tn.esprit.najda.livetrackingservice.messaging.event;

import java.time.Instant;

public record AmbulanceArrivedEvent(
        String eventId,
        String eventType,
        String ambulanceId,
        String incidentId,
        String dispatchId,
        String destinationId,
        String targetType,
        double latitude,
        double longitude,
        Instant occurredAt
) {}