package com.najda.healthmonitoring.dto;

import com.najda.healthmonitoring.entity.DeviceType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record DeviceRequest(
        @NotBlank String serialNumber,
        @NotNull @Positive Long patientId,
        @NotNull DeviceType type
) {
}
