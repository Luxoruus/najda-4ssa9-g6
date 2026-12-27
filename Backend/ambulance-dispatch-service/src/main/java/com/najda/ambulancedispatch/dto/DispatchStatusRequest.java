package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.DispatchStatus;
import jakarta.validation.constraints.NotNull;

public record DispatchStatusRequest(
        @NotNull(message = "status is required")
        DispatchStatus status
) {
}
