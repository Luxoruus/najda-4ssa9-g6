package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.CrewMemberRole;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record CrewMemberRequest(
        @NotBlank(message = "fullName is required")
        String fullName,

        @NotNull(message = "role is required")
        CrewMemberRole role,

        String phone,

        String keycloakUserId
) {
}
