package com.najda.patient.dto;

import com.najda.patient.entity.Role;
import com.najda.patient.entity.User;

// Pas de mot de passe dans la réponse, même haché.
public record UserResponse(Long id, String email, Role role) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getEmail(), user.getRole());
    }
}
