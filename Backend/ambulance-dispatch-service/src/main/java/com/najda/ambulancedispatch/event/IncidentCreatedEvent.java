package com.najda.ambulancedispatch.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.najda.ambulancedispatch.entity.AmbulanceType;
import com.najda.ambulancedispatch.entity.SeverityLevel;
import jakarta.validation.constraints.NotNull;

@JsonIgnoreProperties(ignoreUnknown = true)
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
