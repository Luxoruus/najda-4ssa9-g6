package com.najda.ambulancedispatch.event;

import com.najda.ambulancedispatch.entity.AmbulanceType;
import com.najda.ambulancedispatch.entity.SeverityLevel;
import jakarta.validation.constraints.NotNull;

public record IncidentCreatedEvent(
        String eventId,
        @NotNull Long patientId,
        Long incidentId,
        @NotNull Double latitude,
        @NotNull Double longitude,
        String address,
        SeverityLevel severity,
        AmbulanceType requiredType,
        String requiredSpecialty
) {
}
