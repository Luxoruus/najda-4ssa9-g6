package com.najda.incident.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/** Nom de l'utilisateur connecte (preferred_username de Keycloak), enregistre dans l'historique de l'incident */
public final class CurrentUser {

    private CurrentUser() {
    }

    /** Nom de l'utilisateur connecte, ou la valeur par defaut (securite desactivee, traitement automatique) */
    public static String nameOr(String fallback) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken token && token.getName() != null) {
            return token.getName();
        }
        return fallback;
    }
}
