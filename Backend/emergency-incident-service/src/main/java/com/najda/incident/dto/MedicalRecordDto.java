package com.najda.incident.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Reponse de Patient Service : GET /api/patients/{id}/medical-record.
 * Champs de Nour : groupeSanguin, allergies, antecedents, traitements (comme dans le client de Dispatch).
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MedicalRecordDto(
        Long patientId,
        @JsonAlias("groupeSanguin") String bloodType,
        String allergies,
        @JsonAlias("antecedents") String medicalNotes) {
}
