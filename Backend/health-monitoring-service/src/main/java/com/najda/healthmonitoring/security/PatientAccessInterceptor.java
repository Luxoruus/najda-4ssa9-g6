package com.najda.healthmonitoring.security;

import com.najda.healthmonitoring.exception.BadRequestException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.HandlerMapping;

import java.util.Map;

/**
 * Applique PatientAccess à toutes les lectures de l'API : le patient demandé
 * (paramètre ?patientId= ou chemin /thresholds/{patientId}) doit être celui du compte connecté.
 * Les lectures d'un élément par son identifiant (/anomalies/{id}…) ne sont pas concernées :
 * ces identifiants MongoDB ne se devinent pas.
 */
@Component
@RequiredArgsConstructor
public class PatientAccessInterceptor implements HandlerInterceptor {

    private final PatientAccess patientAccess;

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!"GET".equals(request.getMethod())) {
            return true;
        }
        @SuppressWarnings("unchecked")
        Map<String, String> pathVariables =
                (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE);
        if (pathVariables != null && pathVariables.containsKey("id")) {
            return true;
        }
        String requested = request.getParameter("patientId");
        if (requested == null && pathVariables != null) {
            requested = pathVariables.get("patientId");
        }
        patientAccess.check(parse(requested));
        return true;
    }

    private static Long parse(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ex) {
            throw new BadRequestException("patientId invalide : " + value);
        }
    }
}
