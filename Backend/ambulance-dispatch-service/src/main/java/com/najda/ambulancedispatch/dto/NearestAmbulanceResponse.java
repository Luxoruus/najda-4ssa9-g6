package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.AmbulanceStatus;
import com.najda.ambulancedispatch.entity.AmbulanceType;

public record NearestAmbulanceResponse(
        Long id,
        String plateNumber,
        AmbulanceType type,
        AmbulanceStatus status,
        String baseName,
        Double latitude,
        Double longitude,
        boolean hasActiveCrew,
        Double distanceKm,
        Integer estimatedEtaMinutes
) {
}
