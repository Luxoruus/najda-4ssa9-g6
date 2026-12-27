package com.najda.ambulancedispatch.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import io.swagger.v3.oas.models.servers.Server;
import org.springdoc.core.models.GroupedOpenApi;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI najdaAmbulanceOpenApi(@Value("${server.port:8085}") String port) {
        return new OpenAPI()
                .components(new Components().addSecuritySchemes("keycloak", new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")))
                .addSecurityItem(new SecurityRequirement().addList("keycloak"))
                .info(new Info()
                        .title("Najda — Ambulance & Dispatch Service API")
                        .version("1.0.0")
                        .description("Microservice de gestion de flotte d'ambulances (PostGIS), d'équipages, " +
                                "d'affectation centrée sur le patient (patientId) et de cycle de vie des missions.")
                        .contact(new Contact().name("Meriem Gadrib — Groupe 6 (4SSA9 ESPRIT)")))
                .servers(List.of(new Server().url("http://localhost:" + port).description("Local Ambulance & Dispatch Service")));
    }

    @Bean
    public GroupedOpenApi allApi() {
        return GroupedOpenApi.builder().group("0-all").pathsToMatch("/api/v1/**").build();
    }

    @Bean
    public GroupedOpenApi ambulancesApi() {
        return GroupedOpenApi.builder().group("1-ambulances").pathsToMatch("/api/v1/ambulances", "/api/v1/ambulances/**").build();
    }

    @Bean
    public GroupedOpenApi crewsApi() {
        return GroupedOpenApi.builder().group("2-crews").pathsToMatch("/api/v1/crews", "/api/v1/crews/**").build();
    }

    @Bean
    public GroupedOpenApi dispatchesApi() {
        return GroupedOpenApi.builder().group("3-dispatches").pathsToMatch("/api/v1/dispatches", "/api/v1/dispatches/**").build();
    }

    @Bean
    public GroupedOpenApi eventsApi() {
        return GroupedOpenApi.builder().group("4-events").pathsToMatch("/api/v1/events", "/api/v1/events/**").build();
    }
}