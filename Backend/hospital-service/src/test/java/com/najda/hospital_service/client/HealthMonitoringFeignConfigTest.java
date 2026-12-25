package com.najda.hospital_service.client;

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
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.web.bind.annotation.GetMapping;

import java.io.IOException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Vérifie l'en-tête Authorization réellement envoyé par les clients Feign, avec un petit
 * contexte Spring (Feign seulement) et un faux serveur local.
 */
class HealthMonitoringFeignConfigTest {

    private FakeHttpServer server;

    @BeforeEach
    void demarrer() throws IOException {
        server = new FakeHttpServer();
    }

    @AfterEach
    void arreter() {
        server.close();
    }

    // Un autre client Feign, sans configuration : il ne doit jamais recevoir le jeton
    @FeignClient(name = "autre-service", url = "${hospital.health-monitoring.url}")
    interface OtherClient {
        @GetMapping("/autre")
        String call();
    }

    // Le scan du package client est le même que dans l'application : si la classe de
    // configuration portait @Configuration, l'intercepteur toucherait aussi OtherClient
    @ComponentScan(basePackageClasses = HealthMonitoringClient.class)
    @EnableFeignClients(clients = {HealthMonitoringClient.class, OtherClient.class})
    static class TestApp {
    }

    private ApplicationContextRunner app(boolean authEnabled) {
        return new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(
                        FeignAutoConfiguration.class, HttpMessageConvertersAutoConfiguration.class))
                .withUserConfiguration(TestApp.class)
                .withPropertyValues(
                        "hospital.health-monitoring.service-name=health-monitoring-service",
                        "hospital.health-monitoring.url=" + server.url(),
                        "hospital.vitals.auth.enabled=" + authEnabled,
                        "hospital.vitals.auth.token-url=" + server.url() + "/token",
                        "hospital.vitals.auth.client-id=najda-hospital-service",
                        "hospital.vitals.auth.client-secret=secret-de-test");
    }

    @Test
    @DisplayName("Activé : en-tête Bearer envoyé à Health Monitoring")
    void active_enTeteAjoute() {
        app(true).run(context -> {
            assertThat(context.getBean(HealthMonitoringClient.class).latest(10L).heartRate()).isEqualTo(128);
            assertThat(server.authorizations).containsExactly("Bearer jeton-1");
        });
    }

    @Test
    @DisplayName("Activé : les autres clients Feign ne reçoivent pas le jeton")
    void active_autresClientsInchanges() {
        app(true).run(context -> {
            context.getBean(OtherClient.class).call();
            assertThat(server.authorizations).containsExactly("aucun");
            assertThat(server.tokenRequests).isEmpty();
        });
    }

    @Test
    @DisplayName("Désactivé : aucun en-tête, aucun jeton demandé")
    void desactive_aucunEnTete() {
        app(false).run(context -> {
            context.getBean(HealthMonitoringClient.class).latest(10L);
            assertThat(server.authorizations).containsExactly("aucun");
            assertThat(server.tokenRequests).isEmpty();
        });
    }

    @Test
    @DisplayName("Jeton non obtenu : l'appel part quand même, sans en-tête")
    void echecJeton_appelSansEnTete() {
        server.tokenStatus = 500;
        app(true).run(context -> {
            context.getBean(HealthMonitoringClient.class).latest(10L);
            assertThat(server.authorizations).containsExactly("aucun");
        });
    }

    @Test
    @DisplayName("application.properties : VITALS_AUTH_ENABLED=false coupe le jeton, URL du realm najda local par défaut")
    void interrupteurEtUrlParDefaut() {
        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                // Fixé explicitement : le réglage est activé par défaut
                .withPropertyValues("VITALS_AUTH_ENABLED=false")
                .withBean(KeycloakTokenProvider.class)
                .run(context -> {
                    assertThat(context).hasNotFailed();
                    assertThat(context.getBean(KeycloakTokenProvider.class).getToken()).isEmpty();
                    assertThat(context.getEnvironment().getProperty("hospital.vitals.auth.enabled"))
                            .isEqualTo("false");
                    assertThat(context.getEnvironment().getProperty("hospital.vitals.auth.token-url"))
                            .isEqualTo("http://localhost:8180/realms/najda/protocol/openid-connect/token");
                });
    }
}
