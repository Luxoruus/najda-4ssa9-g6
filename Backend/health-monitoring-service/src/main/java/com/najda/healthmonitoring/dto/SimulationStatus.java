package com.najda.healthmonitoring.dto;

import com.najda.healthmonitoring.entity.SimulationScenario;

import java.time.Instant;

/** État d'une simulation en cours */
public record SimulationStatus(
        String deviceId,
        Long patientId,
        SimulationScenario scenario,
        int intervalSeconds,
        double latitude,
        double longitude,
        Instant startedAt,
        long measurementsSent
) {
}
