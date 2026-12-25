package com.najda.patient.dto;

import com.najda.patient.entity.DossierMedical;

// Réponse lue par Incident (champ "patientId") et par Dispatch (champ "id") :
// les deux ont la même valeur, l'id du patient.
public record DossierMedicalResponse(
        Long id,
        Long patientId,
        String groupeSanguin,
        String allergies,
        String antecedents,
        String traitements
) {
    public static DossierMedicalResponse from(DossierMedical dossier) {
        return new DossierMedicalResponse(
                dossier.getPatientId(),
                dossier.getPatientId(),
                dossier.getGroupeSanguin(),
                dossier.getAllergies(),
                dossier.getAntecedents(),
                dossier.getTraitements()
        );
    }
}
