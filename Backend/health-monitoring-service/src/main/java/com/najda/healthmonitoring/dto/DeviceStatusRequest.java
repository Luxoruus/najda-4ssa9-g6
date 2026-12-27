package com.najda.healthmonitoring.dto;

import jakarta.validation.constraints.NotNull;

public record DeviceStatusRequest(@NotNull Boolean active) {
}
