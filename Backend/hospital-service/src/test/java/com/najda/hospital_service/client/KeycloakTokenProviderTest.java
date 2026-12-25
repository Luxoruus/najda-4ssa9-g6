package com.najda.hospital_service.client;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de l'obtention du jeton, avec un faux serveur de jetons local
 * et une horloge simulée (aucun vrai Keycloak, aucun contexte Spring).
 */
@ExtendWith(OutputCaptureExtension.class)
class KeycloakTokenProviderTest {

    private static final Instant START = Instant.parse("2026-01-01T10:00:00Z");
    private static final String WARNING = "Jeton Keycloak non obtenu";

    private final Clock clock = mock(Clock.class);
    private FakeHttpServer server;

    @BeforeEach
    void demarrer() throws IOException {
        server = new FakeHttpServer();
        when(clock.instant()).thenReturn(START);
    }

    @AfterEach
    void arreter() {
        server.close();
    }

    private KeycloakTokenProvider provider(boolean enabled) {
        return new KeycloakTokenProvider(enabled, server.url() + "/token",
                "najda-hospital-service", "secret-de-test", clock);
    }

    @Test
    @DisplayName("Jeton demandé une fois en client_credentials, puis réutilisé jusqu'à 30 s avant l'expiration")
    void jetonReutilise() {
        KeycloakTokenProvider provider = provider(true);

        assertThat(provider.getToken()).contains("jeton-1");
        when(clock.instant()).thenReturn(START.plusSeconds(269)); // expiration à 300 s, marge de 30 s
        assertThat(provider.getToken()).contains("jeton-1");

        assertThat(server.tokenRequests).containsExactly("POST grant_type=client_credentials"
                + "&client_id=najda-hospital-service&client_secret=secret-de-test");
    }

    @Test
    @DisplayName("Jeton redemandé 30 secondes avant son expiration")
    void jetonRedemande() {
        KeycloakTokenProvider provider = provider(true);

        assertThat(provider.getToken()).contains("jeton-1");
        when(clock.instant()).thenReturn(START.plusSeconds(270));
        assertThat(provider.getToken()).contains("jeton-2");

        assertThat(server.tokenRequests).hasSize(2);
    }

    @Test
    @DisplayName("Refus de Keycloak : pas d'exception, un seul avertissement, puis reprise")
    void refus_unSeulAvertissement(CapturedOutput output) {
        KeycloakTokenProvider provider = provider(true);
        server.tokenStatus = 401;

        assertThat(provider.getToken()).isEmpty();
        assertThat(provider.getToken()).isEmpty();

        assertThat(output.getAll()).containsOnlyOnce(WARNING).doesNotContain("secret-de-test");

        // Keycloak répond de nouveau : le jeton est obtenu à l'appel suivant
        server.tokenStatus = 200;
        assertThat(provider.getToken()).contains("jeton-3");
    }

    @Test
    @DisplayName("Keycloak arrêté : pas d'exception, un seul avertissement")
    void keycloakArrete(CapturedOutput output) {
        KeycloakTokenProvider provider = provider(true);
        server.close();

        assertThat(provider.getToken()).isEmpty();

        assertThat(output.getAll()).containsOnlyOnce(WARNING);
    }

    @Test
    @DisplayName("Authentification désactivée : aucun jeton demandé")
    void desactive_aucunAppel() {
        assertThat(provider(false).getToken()).isEmpty();

        assertThat(server.tokenRequests).isEmpty();
    }
}
