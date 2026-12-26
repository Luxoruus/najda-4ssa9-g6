package tn.esprit.najda.livetrackingservice.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import tn.esprit.najda.livetrackingservice.model.TargetType;

public record SimulateRouteRequest(
        @NotBlank(message = "ambulanceId is required")
        String ambulanceId,

        String incidentId,
        String destinationId,

        @NotNull(message = "origin is required")
        @Valid
        CoordinateDto origin,

        @NotNull(message = "destination is required")
        @Valid
        CoordinateDto destination,

        @Min(200) @Max(10000)
        Long stepIntervalMs,

        @Positive
        Double speedMps,

        // Optional leg. Omitted: the active mission keeps its leg, a new one starts on PATIENT
        TargetType targetType
) {}