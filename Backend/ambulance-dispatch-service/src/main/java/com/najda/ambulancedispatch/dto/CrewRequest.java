package com.najda.ambulancedispatch.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.time.Instant;
import java.util.List;

public record CrewRequest(
        @NotBlank(message = "name is required")
        String name,

        Long ambulanceId,

        Instant shiftStart,

        Instant shiftEnd,

        Boolean active,

        @NotEmpty(message = "At least one crew member is required")
        @Valid
        List<CrewMemberRequest> members
) {
}
