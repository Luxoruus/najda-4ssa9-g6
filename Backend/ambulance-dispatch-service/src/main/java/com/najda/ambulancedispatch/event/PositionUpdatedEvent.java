package com.najda.ambulancedispatch.event;

import jakarta.validation.constraints.NotNull;

public record PositionUpdatedEvent(
        String eventId,
        @NotNull Long ambulanceId,
        @NotNull Double latitude,
        @NotNull Double longitude
) {
}
