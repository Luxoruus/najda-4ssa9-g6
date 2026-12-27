package com.najda.patient.dto;

import com.najda.patient.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Corps JSON attendu par PUT /api/users/{id}
public record UserUpdateRequest(

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "Email invalide")
        @Size(max = 150, message = "L'email ne doit pas dépasser 150 caractères")
        String email,

        // Facultatif : absent ou null = mot de passe inchangé
        @Size(min = 8, max = 72, message = "Le mot de passe doit faire entre 8 et 72 caractères")
        String motDePasse,

        @NotNull(message = "Le rôle est obligatoire : PATIENT, AMBULANCIER ou AIDE")
        Role role
) {
}
