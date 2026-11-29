package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.AmbulanceStatus;
import jakarta.validation.constraints.NotNull;

public record AmbulanceStatusRequest(
        @NotNull(message = "status is required")
        AmbulanceStatus status
) {
}
