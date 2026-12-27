package com.najda.healthmonitoring.dto;

import com.najda.healthmonitoring.entity.VitalThreshold;

import java.time.Instant;

/**
 * Seuils réellement appliqués à une personne : ses seuils personnalisés s'il en a,
 * sinon les seuils par défaut (custom = false). Évite un 404 à chaque rafraîchissement.
 */
public record ThresholdResponse(
        Long patientId,
        Integer minHeartRate,
        Integer maxHeartRate,
        Integer minSpo2,
        Double minTemperature,
        Double maxTemperature,
        Instant updatedAt,
        boolean custom) {

    public static ThresholdResponse of(Long patientId, VitalThreshold t, boolean custom) {
        return new ThresholdResponse(patientId, t.getMinHeartRate(), t.getMaxHeartRate(), t.getMinSpo2(),
                t.getMinTemperature(), t.getMaxTemperature(), t.getUpdatedAt(), custom);
    }
}
