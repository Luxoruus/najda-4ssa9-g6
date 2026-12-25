package com.najda.patient.dto;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Corps JSON attendu par PUT /api/patients/{id}/medical-record. Tous les champs sont facultatifs.
public record DossierMedicalRequest(

        @Pattern(regexp = "^(A|B|AB|O)[+-]$",
                 message = "Groupe sanguin : A+, A-, B+, B-, AB+, AB-, O+ ou O-")
        String groupeSanguin,

        @Size(max = 1000, message = "Les allergies ne doivent pas dépasser 1000 caractères")
        String allergies,

        @Size(max = 2000, message = "Les antécédents ne doivent pas dépasser 2000 caractères")
        String antecedents,

        @Size(max = 2000, message = "Les traitements ne doivent pas dépasser 2000 caractères")
        String traitements
) {
}
