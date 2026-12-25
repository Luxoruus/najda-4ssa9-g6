package com.najda.ambulancedispatch.security;

import com.najda.ambulancedispatch.exception.ForbiddenException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/**
 * Confidentialite : une famille (FAMILY) ou une personne agee (ELDER)
 * ne peut consulter que les missions de SON patient (claim patient_id du JWT Keycloak).
 * Le personnel (OPERATOR, PARAMEDIC, HOSPITAL), les montres (DEVICE) et ADMIN n'ont pas cette limite.
 */
@Component
public class PatientAccess {

    private static final Set<String> UNRESTRICTED = Set.of(
            "ROLE_ADMIN", "ROLE_OPERATOR", "ROLE_PARAMEDIC", "ROLE_HOSPITAL", "ROLE_DEVICE");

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

    public void check(Long patientId) {
        restrictedPatient().ifPresent(own -> {
            if (patientId == null) {
                throw new ForbiddenException("Precisez le patient (patientId)");
            }
            if (!own.equals(patientId)) {
                throw new ForbiddenException("Acces limite au patient n°" + own);
            }
        });
    }
}