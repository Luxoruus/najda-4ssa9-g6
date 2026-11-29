package tn.esprit.najda.livetrackingservice.dto;

import java.time.Instant;

public record AmbulanceLocationResponse(
        String ambulanceId,
        double latitude,
        double longitude,
        double speed,
        double heading,
        String destinationId,
        String activeIncidentId,
        String activeDispatchId,
        Integer estimatedEtaSeconds,
        boolean trackingActive,
        Instant lastUpdatedAt
) {}