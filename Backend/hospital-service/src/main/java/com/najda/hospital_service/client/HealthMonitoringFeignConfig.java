package com.najda.hospital_service.client;

import feign.RequestInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.http.HttpHeaders;

/**
 * Configuration Feign réservée à HealthMonitoringClient (attribut configuration de @FeignClient).
 *
 * Attention : ne pas ajouter @Configuration ici. La classe serait trouvée par le scan de Spring
 * et l'intercepteur s'appliquerait à tous les clients Feign.
 */
public class HealthMonitoringFeignConfig {

    // Ajoute "Authorization: Bearer <jeton>" si un jeton est disponible, sinon ne change rien
    @Bean
    public RequestInterceptor healthMonitoringAuthInterceptor(KeycloakTokenProvider tokenProvider) {
        return template -> tokenProvider.getToken()
                .ifPresent(token -> template.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
