package com.najda.patient.security;

import com.najda.patient.exception.ForbiddenException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/**
 * Confidentialité : une famille (FAMILY) ou une personne âgée (ELDER) ne voit que SON patient.
 * Le patient est fixé dans Keycloak (attribut patient_id de l'utilisateur, copié dans le jeton).
 * Le personnel (opérateur, ambulancier, hôpital) et l'administrateur ne sont pas limités.
 * Même règle que dans Health Monitoring.
 */
@Component
public class PatientAccess {

    private static final Set<String> UNRESTRICTED = Set.of(
            "ROLE_ADMIN", "ROLE_OPERATOR", "ROLE_PARAMEDIC", "ROLE_HOSPITAL");

    /** Patient auquel l'utilisateur connecté est limité ; vide s'il n'a pas de limite (ou si la sécurité est désactivée) */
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
            throw new ForbiddenException("Aucun patient n'est associé à ce compte");
        }
        try {
            return Optional.of(Long.valueOf(patientId.toString()));
        } catch (NumberFormatException ex) {
            throw new ForbiddenException("Patient associé au compte invalide");
        }
    }

    /** Refuse l'accès si l'utilisateur est limité à un autre patient */
    public void check(Long patientId) {
        restrictedPatient().ifPresent(own -> {
            if (!own.equals(patientId)) {
                throw new ForbiddenException("Accès limité au patient n°" + own);
            }
        });
    }
}
