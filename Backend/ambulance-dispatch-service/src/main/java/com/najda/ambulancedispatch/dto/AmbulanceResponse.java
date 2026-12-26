package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.AmbulanceStatus;
import com.najda.ambulancedispatch.entity.AmbulanceType;

import java.time.Instant;
import java.util.List;

public record AmbulanceResponse(
        Long id,
        String plateNumber,
        AmbulanceType type,
        AmbulanceStatus status,
        String baseName,
        Double latitude,
        Double longitude,
        Instant lastPositionAt,
        CrewSummary crew
) {
    public record CrewSummary(
            Long id,
            String name,
            boolean active,
            List<CrewResponse.CrewMemberResponse> members
    ) {}
}
