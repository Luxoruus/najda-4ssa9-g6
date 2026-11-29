package tn.esprit.najda.livetrackingservice.messaging.event;

import java.time.Instant;

public record EtaUpdatedEvent(
        String eventId,
        String eventType,
        String ambulanceId,
        String incidentId,
        String dispatchId,
        String hospitalId,
        int etaSeconds,
        Instant estimatedArrivalTime,
        Instant occurredAt
) {}