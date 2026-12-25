package com.najda.patient.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// En-tête de la documentation Swagger : http://localhost:8081/swagger-ui.html
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI patientServiceOpenApi() {
        return new OpenAPI().info(new Info()
                .title("Najda - Patient Service")
                .version("1.0.0")
                .description("Comptes utilisateurs, fiches patients, dossiers médicaux et contacts d'urgence. "
                        + "Appelé par Health Monitoring, Incident et Ambulance & Dispatch (OpenFeign).")
                .contact(new Contact().name("Nour Sghari - Najda 4SSA9 Groupe 6")));
    }
}
