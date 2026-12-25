package tn.esprit.najda.livetrackingservice.dto;

import java.time.Instant;

public record AmbulanceLocationResponse(
        String ambulanceId,
        Double latitude,   // null until the first GPS fix
        Double longitude,  // null until the first GPS fix
        double speed,
        double heading,
        String destinationId,
        String activeIncidentId,
        String activeDispatchId,
        Integer estimatedEtaSeconds,
        boolean trackingActive,
        Instant lastUpdatedAt
) {}