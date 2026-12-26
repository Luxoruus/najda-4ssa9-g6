package com.najda.ambulancedispatch.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;

/**
 * Consumed from Live Tracking Service when geofencing detects arrival at patient or hospital.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AmbulanceArrivedEvent(
        String eventId,
        @NotNull Long ambulanceId,
        Long dispatchId,
        Long incidentId,
        String destinationId,
        Double latitude,
        Double longitude,
        String targetType
) {
}
