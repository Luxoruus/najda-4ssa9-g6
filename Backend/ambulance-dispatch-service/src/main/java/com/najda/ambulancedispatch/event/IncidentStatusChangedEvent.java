package com.najda.ambulancedispatch.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;

@JsonIgnoreProperties(ignoreUnknown = true)
public record IncidentStatusChangedEvent(
        String eventId,
        String eventType,
        @NotNull Long incidentId,
        Long patientId,
        String reason
) {
}
