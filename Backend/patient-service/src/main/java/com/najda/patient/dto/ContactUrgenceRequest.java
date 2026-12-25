package com.najda.patient.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// Corps JSON attendu par POST et PUT /api/patients/{id}/emergency-contacts
public record ContactUrgenceRequest(

        @NotBlank(message = "Le nom est obligatoire")
        @Size(max = 100, message = "Le nom ne doit pas dépasser 100 caractères")
        String nom,

        @NotBlank(message = "Le téléphone est obligatoire")
        @Pattern(regexp = "^\\+?[0-9]{8,15}$",
                 message = "Téléphone : 8 à 15 chiffres, éventuellement précédés de +")
        String telephone,

        @NotBlank(message = "Le lien avec le patient est obligatoire (ex. Fils, Fille, Épouse)")
        @Size(max = 50, message = "Le lien ne doit pas dépasser 50 caractères")
        String lien
) {
}
