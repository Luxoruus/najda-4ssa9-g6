package com.najda.hospital_service.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;

/**
 * Dernière mesure d'un patient, renvoyée par le service Health Monitoring.
 * Seuls les champs utiles au service hôpital sont déclarés ; les autres sont ignorés.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MeasurementResponse(
        Long patientId,
        // Pouls en battements par minute
        Integer heartRate,
        // Saturation en oxygène, en %
        Integer spo2,
        Instant timestamp
) {
}
