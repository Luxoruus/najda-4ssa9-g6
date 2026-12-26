package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.RouteLeg;

public record RouteResponse(
        Long id,
        RouteLeg leg,
        Double originLat,
        Double originLng,
        Double destinationLat,
        Double destinationLng,
        Double distanceKm,
        Integer durationMinutes,
        boolean currentLeg
) {
}
