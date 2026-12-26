package tn.esprit.najda.livetrackingservice.messaging.event;

import java.time.Instant;

public record AmbulanceAssignedEvent(
        String eventId,
        String eventType,
        String dispatchId,
        String incidentId,
        String ambulanceId,
        String patientId,
        String hospitalId,
        Double ambulanceLatitude,
        Double ambulanceLongitude,
        Double destinationLatitude,
        Double destinationLongitude,
        Instant occurredAt
) {}