package com.najda.incident.security;

import com.najda.incident.exception.ForbiddenException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/**
 * Confidentialite : une famille (FAMILY) ou une personne agee (ELDER) n'agit que sur SON patient.
 * Le patient est fixe dans Keycloak (attribut patient_id de l'utilisateur, copie dans le jeton).
 * Le personnel et l'administrateur ne sont pas limites.
 */
@Component
public class PatientAccess {

    private static final Set<String> UNRESTRICTED = Set.of(
            "ROLE_ADMIN", "ROLE_OPERATOR", "ROLE_PARAMEDIC", "ROLE_HOSPITAL");

    /** Patient auquel l'utilisateur connecte est limite ; vide s'il n'a pas de limite (ou si la securite est desactivee) */
    public Optional<Long> restrictedPatient() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken token)) {
            return Optional.empty();
        }
        boolean unrestricted = authentication.getAuthorities().stream()
                .anyMatch(authority -> UNRESTRICTED.contains(authority.getAuthority()));
        if (unrestricted) {
            return Optional.empty();
        }
        Object patientId = token.getToken().getClaims().get("patient_id");
        if (patientId == null) {
            throw new ForbiddenException("Aucun patient n'est associe a ce compte");
        }
        try {
            return Optional.of(Long.valueOf(patientId.toString()));
        } catch (NumberFormatException ex) {
            throw new ForbiddenException("Patient associe au compte invalide");
        }
    }

    /** Refuse l'acces si l'utilisateur est limite a un autre patient */
    public void check(Long patientId) {
        restrictedPatient().ifPresent(own -> {
            if (!own.equals(patientId)) {
                throw new ForbiddenException("Acces limite au patient n°" + own);
            }
        });
    }
}
