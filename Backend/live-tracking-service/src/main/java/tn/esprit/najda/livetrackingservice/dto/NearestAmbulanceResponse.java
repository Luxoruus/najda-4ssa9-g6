package tn.esprit.najda.livetrackingservice.dto;

import java.time.Instant;

public record NearestAmbulanceResponse(
        String ambulanceId,
        double latitude,
        double longitude,
        double distanceInMeters,
        double speed,
        double heading,
        boolean trackingActive,
        Instant lastUpdatedAt
) {}