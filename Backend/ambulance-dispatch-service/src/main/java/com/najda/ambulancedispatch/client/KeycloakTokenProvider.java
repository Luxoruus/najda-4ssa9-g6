package com.najda.ambulancedispatch.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Obtient un jeton Keycloak pour le compte de service najda-dispatch-service (flux client_credentials).
 *
 * Le jeton est gardé en mémoire et redemandé seulement 30 secondes avant son expiration.
 * En cas d'échec, aucune exception ne sort : l'appel continue sans jeton.
 * Activé par défaut. Désactivable avec najda.patient.auth.enabled=false (PATIENT_AUTH_ENABLED=false).
 */
@Slf4j
@Component
public class KeycloakTokenProvider {

    // Marge avant l'expiration : évite d'envoyer un jeton qui expire pendant l'appel
    private static final Duration EXPIRY_MARGIN = Duration.ofSeconds(30);

    private final boolean enabled;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;
    private final Clock clock;
    private final RestClient restClient;

    private String token;                    // dernier jeton obtenu
    private Instant renewAt = Instant.MIN;   // à partir de cet instant, on redemande un jeton
    private boolean failureLogged;           // évite de répéter l'avertissement tant que la panne dure

    @Autowired
    public KeycloakTokenProvider(
            @Value("${najda.patient.auth.enabled:true}") boolean enabled,
            @Value("${najda.patient.auth.token-url:http://localhost:8180/realms/najda/protocol/openid-connect/token}") String tokenUrl,
            @Value("${najda.patient.auth.client-id:najda-dispatch-service}") String clientId,
            @Value("${najda.patient.auth.client-secret:najda-dispatch-secret}") String clientSecret) {
        this(enabled, tokenUrl, clientId, clientSecret, Clock.systemUTC());
    }

    // Constructeur des tests : l'horloge est remplaçable pour simuler l'expiration
    KeycloakTokenProvider(boolean enabled, String tokenUrl, String clientId, String clientSecret, Clock clock) {
        this.enabled = enabled;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        this.clock = clock;

        // Mêmes délais courts que l'appel Feign : un Keycloak lent ne bloque pas le traitement
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(1));
        requestFactory.setReadTimeout(Duration.ofSeconds(2));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /** Jeton valide, ou vide si l'authentification est désactivée ou si Keycloak ne répond pas. */
    public synchronized Optional<String> getToken() {
        if (!enabled) {
            return Optional.empty();
        }
        if (token == null || !clock.instant().isBefore(renewAt)) {
            requestToken();
        }
        return Optional.ofNullable(token);
    }

    // Demande un nouveau jeton. Aucune exception ne sort de cette méthode.
    private void requestToken() {
        token = null;
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("grant_type", "client_credentials");
            form.add("client_id", clientId);
            form.add("client_secret", clientSecret);

            TokenResponse response = restClient.post()
                    .uri(tokenUrl)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(TokenResponse.class);

            if (response == null || response.accessToken() == null || response.accessToken().isBlank()) {
                logFailure("réponse sans jeton");
                return;
            }
            token = response.accessToken();
            renewAt = clock.instant().plusSeconds(response.expiresIn()).minus(EXPIRY_MARGIN);
            failureLogged = false;
        } catch (Exception ex) {
            // Seul le type d'erreur est écrit : ni le secret ni la réponse de Keycloak dans les logs
            logFailure(ex.getClass().getSimpleName());
        }
    }

    // Un seul avertissement par panne : il redevient possible après un jeton obtenu
    private void logFailure(String reason) {
        if (!failureLogged) {
            log.warn("Jeton Keycloak non obtenu ({}), appels à Patient Service sans jeton", reason);
            failureLogged = true;
        }
    }

    // Champs utiles de la réponse de Keycloak (les autres sont ignorés)
    record TokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") long expiresIn) {
    }
}
