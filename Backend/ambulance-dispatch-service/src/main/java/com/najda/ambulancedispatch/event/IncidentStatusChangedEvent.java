package com.najda.ambulancedispatch.event;

import jakarta.validation.constraints.NotNull;

public record IncidentStatusChangedEvent(
        String eventId,
        String eventType,
        @NotNull Long incidentId,
        Long patientId,
        String reason
) {
}
