package com.najda.ambulancedispatch.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

/**
 * Configuration Feign réservée à PatientClient (attribut configuration de @FeignClient).
 *
 * Attention : ne pas ajouter @Configuration ici. La classe serait trouvée par le scan de Spring
 * et l'intercepteur s'appliquerait à tous les clients Feign (y compris HospitalClient).
 */
public class PatientFeignConfig {

    /**
     * Ajoute "Authorization: Bearer <jeton service>" lorsqu'aucun JWT utilisateur n'est présent
     * (ex: consommation RabbitMQ, tâches planifiées). Sur une requête HTTP authentifiée, le bean
     * global bearerTokenRelay de SecurityConfig relaie déjà le jeton utilisateur.
     */
    @Bean
    public RequestInterceptor patientAuthInterceptor(KeycloakTokenProvider tokenProvider) {
        return template -> {
            if (template.headers().containsKey(HttpHeaders.AUTHORIZATION)) {
                return;
            }
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken) {
                return;
            }
            tokenProvider.getToken()
                    .ifPresent(token -> template.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
        };
    }
}
