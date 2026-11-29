package com.najda.healthmonitoring.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;

public record MeasurementRequest(
        @NotBlank String deviceId,
        @NotNull @PastOrPresent Instant timestamp,
        @Min(0) @Max(300) Integer heartRate,
        @Min(0) @Max(100) Integer spo2,
        @DecimalMin("25.0") @DecimalMax("45.0") Double temperature,
        @PositiveOrZero Double acceleration,
        Boolean fallDetected,
        @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude
) {
}
