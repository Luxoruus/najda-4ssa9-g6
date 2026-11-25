package com.najda.incident.dto;

/**
 * Reponse de Patient Service : GET /api/patients/{id}/medical-record.
 * A aligner avec Nour (noms et types des champs).
 */
public record MedicalRecordDto(Long patientId, String bloodType, String allergies, String medicalNotes) {
}
