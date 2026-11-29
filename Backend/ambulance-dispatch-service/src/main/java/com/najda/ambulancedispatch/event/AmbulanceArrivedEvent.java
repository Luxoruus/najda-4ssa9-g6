package com.najda.ambulancedispatch.event;

import jakarta.validation.constraints.NotNull;

/**
 * Consumed from Live Tracking Service when geofencing detects arrival at patient or hospital.
 */
public record AmbulanceArrivedEvent(
        String eventId,
        @NotNull Long ambulanceId,
        Long dispatchId,
        String targetType
) {
}
