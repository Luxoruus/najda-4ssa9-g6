package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.AmbulanceType;
import com.najda.ambulancedispatch.entity.SeverityLevel;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

public record AutoDispatchRequest(
        @NotNull(message = "patientId is required")
        Long patientId,

        Long incidentId,

        @NotNull(message = "pickupLat is required")
        @DecimalMin("-90.0") @DecimalMax("90.0")
        Double pickupLat,

        @NotNull(message = "pickupLng is required")
        @DecimalMin("-180.0") @DecimalMax("180.0")
        Double pickupLng,

        String patientAddress,

        SeverityLevel severity,

        AmbulanceType requiredType,

        String requiredSpecialty,

        Long hospitalId
) {
}
