package com.najda.patient.security;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

/**
 * Applique PatientAccess à toutes les requêtes /api/patients/{id}/… :
 * le patient du chemin ({id} pour la fiche, {patientId} pour le dossier et les contacts)
 * doit être celui du compte connecté quand ce compte est limité à un patient.
 * La liste et la recherche (pas de patient dans le chemin) sont réservées au personnel par SecurityConfig.
 */
@Component
public class PatientAccessInterceptor implements HandlerInterceptor {

    private final PatientAccess patientAccess;

    public PatientAccessInterceptor(PatientAccess patientAccess) {
        this.patientAccess = patientAccess;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        @SuppressWarnings("unchecked")
        Map<String, String> pathVariables =
                (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (pathVariables == null) {
            return true;
        }
        String requested = pathVariables.containsKey("patientId") ? pathVariables.get("patientId") : pathVariables.get("id");
        if (requested == null) {
            return true;
        }
        try {
            patientAccess.check(Long.valueOf(requested));
        } catch (NumberFormatException ex) {
            // /api/patients/abc : le contrôleur répond 400, aucune donnée n'est lue
        }
        return true;
    }
}
