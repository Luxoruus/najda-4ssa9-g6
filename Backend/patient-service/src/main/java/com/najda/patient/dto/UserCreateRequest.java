package com.najda.patient.dto;

import com.najda.patient.entity.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Corps JSON attendu par POST /api/users : pas d'id, la base le génère.
public record UserCreateRequest(

        @NotBlank(message = "L'email est obligatoire")
        @Email(message = "Email invalide")
        @Size(max = 150, message = "L'email ne doit pas dépasser 150 caractères")
        String email,

        @NotBlank(message = "Le mot de passe est obligatoire")
        @Size(min = 8, max = 72, message = "Le mot de passe doit faire entre 8 et 72 caractères")
        String motDePasse,

        @NotNull(message = "Le rôle est obligatoire : PATIENT, AMBULANCIER ou AIDE")
        Role role
) {
}
