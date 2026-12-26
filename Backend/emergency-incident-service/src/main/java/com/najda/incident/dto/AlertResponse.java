package com.najda.incident.dto;

import com.najda.incident.entity.Alert;
import com.najda.incident.entity.enums.AlertSource;
import com.najda.incident.entity.enums.AlertStatus;
import com.najda.incident.entity.enums.Priority;

import java.time.Instant;

public record AlertResponse(
        Long id, Long patientId, String deviceId, AlertSource source, Priority severity, String details,
        Double latitude, Double longitude, AlertStatus status,
        Instant createdAt, Instant expiresAt, Long incidentId) {

    public static AlertResponse from(Alert a) {
        return new AlertResponse(a.getId(), a.getPatientId(), a.getDeviceId(), a.getSource(), a.getSeverity(),
                a.getDetails(), a.getLatitude(), a.getLongitude(), a.getStatus(),
                a.getCreatedAt(), a.getExpiresAt(), a.getIncidentId());
    }
}
