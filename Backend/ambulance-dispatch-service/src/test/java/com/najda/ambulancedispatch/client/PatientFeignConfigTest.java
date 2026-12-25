package com.najda.ambulancedispatch.client;

import feign.RequestInterceptor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.converter.autoconfigure.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.cloud.openfeign.FeignAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.io.IOException;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vérifie l'en-tête Authorization réellement envoyé par PatientClient, avec un petit contexte
 * Spring (Feign seulement) et un faux serveur local.
 */
class PatientFeignConfigTest {

    private FakeHttpServer server;

    @BeforeEach
    void demarrer() throws IOException {
        SecurityContextHolder.clearContext();
        server = new FakeHttpServer();
    }

    @AfterEach
    void arreter() {
        SecurityContextHolder.clearContext();
        server.close();
    }

    // Si PatientFeignConfig portait @Configuration, l'intercepteur toucherait aussi HospitalClient
    @ComponentScan(basePackageClasses = PatientClient.class)
    @EnableFeignClients(clients = {PatientClient.class, HospitalClient.class})
    static class TestApp {
    }

    // Simule le bean global bearerTokenRelay défini dans SecurityConfig
    static class RelayConfig {
        @Bean
        RequestInterceptor bearerTokenRelay() {
            return template -> {
                if (template.headers().containsKey("Authorization")) {
                    return;
                }
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth instanceof JwtAuthenticationToken token) {
                    template.header("Authorization", "Bearer " + token.getToken().getTokenValue());
                }
            };
        }
    }

    private ApplicationContextRunner app(boolean authEnabled) {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        FeignAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class))
                .withUserConfiguration(TestApp.class)
                .withPropertyValues(
                        "najda.services.patient-url=" + server.url(),
                        "najda.services.hospital-url=" + server.url(),
                        "najda.patient.auth.enabled=" + authEnabled,
                        "najda.patient.auth.token-url=" + server.url() + "/token",
                        "najda.patient.auth.client-id=najda-dispatch-service",
                        "najda.patient.auth.client-secret=secret-de-test");
    }

    @Test
    @DisplayName("Activé sans JWT utilisateur (RabbitMQ) : en-tête Bearer service envoyé à Patient Service")
    void active_enTeteAjoute() {
        app(true).run(context -> {
            assertThat(context.getBean(PatientClient.class).getPatientById(10L).prenom()).isEqualTo("Ahmed");
            assertThat(server.authorizations).containsExactly("Bearer jeton-1");
        });
    }

    @Test
    @DisplayName("Activé : HospitalClient ne reçoit pas le jeton de service réservé à PatientClient")
    void active_autresClientsInchanges() {
        app(true).run(context -> {
            assertThat(context.getBean(HospitalClient.class).getHospitalById(1L).name()).isEqualTo("CHU Charles Nicolle");
            assertThat(server.authorizations).containsExactly("aucun");
            assertThat(server.tokenRequests).isEmpty();
        });
    }

    @Test
    @DisplayName("Requête HTTP avec JWT utilisateur : le jeton utilisateur est relayé sans doublon")
    void requeteHttp_relaisSansDoublon() {
        Jwt userJwt = new Jwt("user-jwt-123", Instant.now(), Instant.now().plusSeconds(300),
                Map.of("alg", "RS256"), Map.of("sub", "operator1"));
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(userJwt, List.of()));

        app(true).withUserConfiguration(RelayConfig.class).run(context -> {
            context.getBean(PatientClient.class).getPatientById(10L);
            assertThat(server.authorizations).containsExactly("Bearer user-jwt-123");
            assertThat(server.tokenRequests).isEmpty();
        });
    }

    @Test
    @DisplayName("Désactivé : aucun en-tête, aucun jeton demandé")
    void desactive_aucunEnTete() {
        app(false).run(context -> {
            context.getBean(PatientClient.class).getPatientById(10L);
            assertThat(server.authorizations).containsExactly("aucun");
            assertThat(server.tokenRequests).isEmpty();
        });
    }

    @Test
    @DisplayName("Jeton non obtenu : l'appel part quand même, sans en-tête")
    void echecJeton_appelSansEnTete() {
        server.tokenStatus = 500;
        app(true).run(context -> {
            context.getBean(PatientClient.class).getPatientById(10L);
            assertThat(server.authorizations).containsExactly("aucun");
        });
    }

    @Test
    @DisplayName("application.properties : PATIENT_AUTH_ENABLED=false coupe le jeton, URL et client-id par défaut")
    void interrupteurEtDefautsApplicationProperties() {
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues(
                        "spring.config.location=file:src/main/resources/application.properties",
                        "PATIENT_AUTH_ENABLED=false")
                .withBean(KeycloakTokenProvider.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(KeycloakTokenProvider.class).getToken()).isEmpty();
                    assertThat(context.getEnvironment().getProperty("najda.patient.auth.enabled"))
                            .isEqualTo("false");
                    assertThat(context.getEnvironment().getProperty("najda.patient.auth.token-url"))
                            .isEqualTo("http://localhost:8180/realms/najda/protocol/openid-connect/token");
                    assertThat(context.getEnvironment().getProperty("najda.patient.auth.client-id"))
                            .isEqualTo("najda-dispatch-service");
                    assertThat(context.getEnvironment().getProperty("najda.patient.auth.client-secret"))
                            .isEqualTo("najda-dispatch-secret");
                });
    }
}
