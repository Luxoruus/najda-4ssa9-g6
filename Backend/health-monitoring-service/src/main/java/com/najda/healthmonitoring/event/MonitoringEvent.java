package com.najda.healthmonitoring.event;

import com.najda.healthmonitoring.entity.Anomaly;

import java.time.Instant;

/**
 * Événement publié sur RabbitMQ (FallDetected, VitalSignAbnormal, SosTriggered).
 * eventId = id de l'anomalie : le même événement republié garde le même id,
 * ce qui permet aux consommateurs d'ignorer les doublons.
 */
public record MonitoringEvent(
        String eventId,
        String eventType,
        Long patientId,
        String deviceId,
        String measurementId,
        String severity,
        String details,
        Double latitude,
        Double longitude,
        Instant occurredAt
) {

    public static MonitoringEvent from(Anomaly anomaly) {
        String eventType = switch (anomaly.getType()) {
            case FALL -> "FallDetected";
            case VITAL_SIGN -> "VitalSignAbnormal";
            case SOS -> "SosTriggered";
        };
        return new MonitoringEvent(
                anomaly.getId(),
                eventType,
                anomaly.getPatientId(),
                anomaly.getDeviceId(),
                anomaly.getMeasurementId(),
                anomaly.getSeverity().name(),
                anomaly.getDetails(),
                anomaly.getLatitude(),
                anomaly.getLongitude(),
                anomaly.getDetectedAt()
        );
    }
}
