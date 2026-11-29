package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.AmbulanceStatus;
import com.najda.ambulancedispatch.entity.AmbulanceType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

@Schema(description = "Création ou mise à jour d'une ambulance (coordonnées converties en Point PostGIS 4326)")
public record AmbulanceRequest(

        @Schema(example = "SAMU-TUN-06")
        @NotBlank(message = "plateNumber is required")
        String plateNumber,

        @Schema(example = "MEDICALIZED")
        @NotNull(message = "type is required")
        AmbulanceType type,

        @Schema(example = "AVAILABLE")
        AmbulanceStatus status,

        @Schema(example = "Base Bab Saadoun")
        @NotBlank(message = "baseName is required")
        String baseName,

        @Schema(example = "36.8065")
        @NotNull(message = "latitude is required")
        @DecimalMin("-90.0") @DecimalMax("90.0")
        Double latitude,

        @Schema(example = "10.1580")
        @NotNull(message = "longitude is required")
        @DecimalMin("-180.0") @DecimalMax("180.0")
        Double longitude,

        @Schema(description = "Optional active crew ID to link immediately")
        Long crewId
) {
}
