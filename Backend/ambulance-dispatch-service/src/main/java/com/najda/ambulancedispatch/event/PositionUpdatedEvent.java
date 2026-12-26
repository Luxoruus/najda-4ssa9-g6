package com.najda.ambulancedispatch.event;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import jakarta.validation.constraints.NotNull;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PositionUpdatedEvent(
        String eventId,
        @NotNull Long ambulanceId,
        @NotNull Double latitude,
        @NotNull Double longitude
) {
}
