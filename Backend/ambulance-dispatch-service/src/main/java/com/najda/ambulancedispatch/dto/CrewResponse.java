package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.CrewMemberRole;

import java.time.Instant;
import java.util.List;

public record CrewResponse(
        Long id,
        String name,
        Long ambulanceId,
        String ambulancePlateNumber,
        Instant shiftStart,
        Instant shiftEnd,
        boolean active,
        List<CrewMemberResponse> members
) {
    public record CrewMemberResponse(
            Long id,
            String fullName,
            CrewMemberRole role,
            String phone,
            String keycloakUserId
    ) {}
}
