package com.najda.hospital_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Corps de POST /api/hospitals/{id}/ehr.
 * Les annotations de validation déclenchent une erreur 400 si elles ne sont pas respectées.
 */
public record MedicalRecordTransferRequest(

        @NotNull(message = "L'identifiant du patient est obligatoire")
        Long patientId,

        @NotNull(message = "L'identifiant de l'incident est obligatoire")
        Long incidentId,

        // Une référence au dossier, pas son contenu (255 = taille de la colonne en base)
        @NotBlank(message = "La référence du dossier est obligatoire")
        @Size(max = 255, message = "La référence du dossier ne peut pas dépasser 255 caractères")
        String recordReference
) {
}
