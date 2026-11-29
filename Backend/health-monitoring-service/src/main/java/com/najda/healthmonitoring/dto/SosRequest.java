package com.najda.healthmonitoring.dto;

import jakarta.validation.constraints.NotBlank;

public record SosRequest(@NotBlank String deviceId) {
}
