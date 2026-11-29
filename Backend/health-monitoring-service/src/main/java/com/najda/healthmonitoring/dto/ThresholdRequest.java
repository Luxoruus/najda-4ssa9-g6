package com.najda.healthmonitoring.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record ThresholdRequest(
        @NotNull @Min(20) @Max(250) Integer minHeartRate,
        @NotNull @Min(20) @Max(250) Integer maxHeartRate,
        @NotNull @Min(50) @Max(100) Integer minSpo2,
        @NotNull @DecimalMin("30.0") @DecimalMax("42.0") Double minTemperature,
        @NotNull @DecimalMin("30.0") @DecimalMax("42.0") Double maxTemperature
) {
}
