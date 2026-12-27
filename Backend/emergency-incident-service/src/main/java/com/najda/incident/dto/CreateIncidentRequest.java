package com.najda.incident.dto;

import com.najda.incident.entity.enums.Priority;
import jakarta.validation.constraints.*;

/** Creation manuelle d'un incident par l'operateur (POST /api/v1/incidents). */
public record CreateIncidentRequest(
        @NotNull Long patientId,
        @NotNull Priority priority,
        @NotBlank @Size(max = 500) String reason,
        @DecimalMin("-90") @DecimalMax("90") Double latitude,
        @DecimalMin("-180") @DecimalMax("180") Double longitude) {
}
