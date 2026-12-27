package com.najda.healthmonitoring.dto;

import com.najda.healthmonitoring.entity.SimulationScenario;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

/**
 * Démarrage du simulateur pour un appareil.
 * Champs facultatifs : scénario NORMAL, une mesure toutes les 5 s, position au centre de Tunis.
 */
public record SimulationRequest(
        @NotBlank String deviceId,
        SimulationScenario scenario,
        @Min(2) @Max(60) Integer intervalSeconds,
        @DecimalMin("-90.0") @DecimalMax("90.0") Double latitude,
        @DecimalMin("-180.0") @DecimalMax("180.0") Double longitude
) {
}
