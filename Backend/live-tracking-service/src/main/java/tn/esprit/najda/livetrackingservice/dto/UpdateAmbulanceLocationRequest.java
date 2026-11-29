package tn.esprit.najda.livetrackingservice.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.time.Instant;

public record UpdateAmbulanceLocationRequest(
        @NotNull(message = "latitude is required")
        @DecimalMin(value = "-90.0", message = "latitude must be >= -90")
        @DecimalMax(value = "90.0", message = "latitude must be <= 90")
        Double latitude,

        @NotNull(message = "longitude is required")
        @DecimalMin(value = "-180.0", message = "longitude must be >= -180")
        @DecimalMax(value = "180.0", message = "longitude must be <= 180")
        Double longitude,

        @PositiveOrZero(message = "speed must be >= 0")
        Double speed,

        @DecimalMin(value = "0.0", message = "heading must be between 0 and 360")
        @DecimalMax(value = "360.0", message = "heading must be between 0 and 360")
        Double heading,

        Instant timestamp
) {}