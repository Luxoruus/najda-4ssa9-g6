package com.najda.incident.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;

/**
 * Configuration Feign reservee a PatientClient (attribut configuration de @FeignClient).
 *
 * Pas de @Configuration ici : la classe serait trouvee par le scan de Spring
 * et l'intercepteur s'appliquerait a tous les clients Feign.
 */
public class PatientFeignConfig {

    /** Ajoute « Authorization: Bearer <jeton du compte de service> » si un jeton est disponible */
    @Bean
    public RequestInterceptor patientAuthInterceptor(KeycloakTokenProvider tokenProvider) {
        return template -> tokenProvider.getToken()
                .ifPresent(token -> template.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
