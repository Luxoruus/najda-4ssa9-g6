package tn.esprit.najda.livetrackingservice.dto;

import java.time.Instant;
import java.util.List;

public record RouteResponse(
        String routeId,
        String incidentId,
        String ambulanceId,
        CoordinateDto origin,
        CoordinateDto destination,
        List<CoordinateDto> pathPoints,
        double distanceInMeters,
        int estimatedTimeInSeconds,
        String provider,
        Instant updatedAt
) {}