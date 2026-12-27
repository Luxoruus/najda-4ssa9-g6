package com.najda.incident.dto;

import com.najda.incident.entity.Incident;
import com.najda.incident.entity.enums.IncidentStatus;
import com.najda.incident.entity.enums.Priority;

import java.time.Instant;

/** Fiche d'incident. ambulanceLocation n'est rempli que par GET /{id} (null si Live Tracking ne repond pas). */
public record IncidentResponse(
        Long id, Long patientId, Long alertId, IncidentStatus status, Priority priority, String reason,
        Double latitude, Double longitude,
        boolean medicalRecordAvailable, String bloodType, String allergies, String medicalNotes,
        Long ambulanceId, Long hospitalId, Integer etaMinutes,
        Instant createdAt, Instant updatedAt, Instant closedAt,
        AmbulanceLocation ambulanceLocation) {

    public static IncidentResponse from(Incident i) {
        return from(i, null);
    }

    public static IncidentResponse from(Incident i, AmbulanceLocation location) {
        return new IncidentResponse(i.getId(), i.getPatientId(), i.getAlertId(), i.getStatus(), i.getPriority(),
                i.getReason(), i.getLatitude(), i.getLongitude(),
                i.isMedicalRecordAvailable(), i.getBloodType(), i.getAllergies(), i.getMedicalNotes(),
                i.getAmbulanceId(), i.getHospitalId(), i.getEtaMinutes(),
                i.getCreatedAt(), i.getUpdatedAt(), i.getClosedAt(), location);
    }
}
