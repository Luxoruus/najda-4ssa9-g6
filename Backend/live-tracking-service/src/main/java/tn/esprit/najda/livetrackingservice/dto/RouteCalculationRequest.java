package tn.esprit.najda.livetrackingservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record RouteCalculationRequest(
        String incidentId,
        String ambulanceId,

        @NotNull(message = "origin is required")
        @Valid
        CoordinateDto origin,

        @NotNull(message = "destination is required")
        @Valid
        CoordinateDto destination
) {}