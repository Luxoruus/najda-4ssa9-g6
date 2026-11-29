package com.najda.ambulancedispatch.dto;

import jakarta.validation.constraints.NotBlank;

public record DispatchCancelRequest(
        @NotBlank(message = "reason is required")
        String reason
) {
}
