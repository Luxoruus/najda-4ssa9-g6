package com.najda.incident.client;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Jeton Keycloak du compte de service de l'Incident Service (flux client_credentials, client najda-incident-service).
 *
 * Il sert a lire le dossier medical chez Patient Service, protege par Keycloak : la plupart des incidents
 * naissent d'un evenement RabbitMQ (chute, SOS), sans utilisateur connecte dont on pourrait relayer le jeton.
 * Meme principe que le compte de service du service Hopital.
 *
 * Le jeton est garde en memoire et redemande 30 secondes avant son expiration.
 * En cas d'echec, aucune exception ne sort : l'appel part sans jeton et le fallback de PatientClient prend le relais.
 * Desactivable avec najda.service-account.enabled=false (SERVICE_ACCOUNT_ENABLED=false).
 */
@Slf4j
@Component
public class KeycloakTokenProvider {

    private static final Duration EXPIRY_MARGIN = Duration.ofSeconds(30);

    private final boolean enabled;
    private final String tokenUrl;
    private final String clientId;
    private final String clientSecret;
    private final RestClient restClient;

    private String token;
    private Instant renewAt = Instant.MIN;
    private boolean failureLogged;

    public KeycloakTokenProvider(
            @Value("${najda.service-account.enabled:true}") boolean enabled,
            @Value("${najda.service-account.token-url}") String tokenUrl,
            @Value("${najda.service-account.client-id}") String clientId,
            @Value("${najda.service-account.client-secret}") String clientSecret) {
        this.enabled = enabled;
        this.tokenUrl = tokenUrl;
        this.clientId = clientId;
        this.clientSecret = clientSecret;
        // Delais courts : un Keycloak lent ne doit pas retarder la creation de l'incident
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofSeconds(1));
        requestFactory.setReadTimeout(Duration.ofSeconds(2));
        this.restClient = RestClient.builder().requestFactory(requestFactory).build();
    }

    /** Jeton valide, ou vide si le compte de service est desactive ou si Keycloak ne repond pas */
    public synchronized Optional<String> getToken() {
        if (!enabled) {
            return Optional.empty();
        }
        if (token == null || !Instant.now().isBefore(renewAt)) {
            requestToken();
        }
        return Optional.ofNullable(token);
    }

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
                logFailure("reponse sans jeton");
                return;
            }
            token = response.accessToken();
            renewAt = Instant.now().plusSeconds(response.expiresIn()).minus(EXPIRY_MARGIN);
            failureLogged = false;
        } catch (Exception ex) {
            // seul le type d'erreur est ecrit : ni le secret ni la reponse de Keycloak dans les logs
            logFailure(ex.getClass().getSimpleName());
        }
    }

    private void logFailure(String reason) {
        if (!failureLogged) {
            log.warn("Jeton Keycloak non obtenu ({}) : appels a Patient Service sans jeton", reason);
            failureLogged = true;
        }
    }

    record TokenResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("expires_in") long expiresIn) {
    }
}
