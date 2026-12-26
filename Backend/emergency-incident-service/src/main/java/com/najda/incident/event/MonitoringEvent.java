package com.najda.incident.event;

import java.time.Instant;

/**
 * Evenement de Health Monitoring (exchange monitoring.events).
 * eventType : FallDetected, VitalSignAbnormal ou SosTriggered.
 * severity : LOW, MEDIUM, HIGH ou CRITICAL (memes valeurs que Priority).
 */
public record MonitoringEvent(
        String eventId, String eventType, Long patientId, String deviceId, String measurementId,
        String severity, String details, Double latitude, Double longitude, Instant occurredAt) {
}
