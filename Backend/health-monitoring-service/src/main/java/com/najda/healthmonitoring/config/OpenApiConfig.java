package com.najda.healthmonitoring.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Titre et description affichés dans Swagger UI (http://localhost:8082/swagger-ui.html) */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI healthMonitoringOpenApi() {
        // bouton « Authorize » : coller un jeton Keycloak pour essayer l'API depuis Swagger UI
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("keycloak", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP).scheme("bearer").bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("keycloak"))
                .info(new Info()
                .title("Najda - Health Monitoring Service")
                .version("1.0.0")
                .description("Réception des mesures (pouls, SpO2, température, chute), gestion des appareils "
                        + "et des seuils vitaux, détection des anomalies et publication des événements RabbitMQ.")
                .contact(new Contact().name("Samar Zeidi - Najda 4SSA9 Groupe 6")));
    }
}
