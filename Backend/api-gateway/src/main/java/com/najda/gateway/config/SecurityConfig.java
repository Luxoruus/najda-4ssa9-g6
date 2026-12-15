package com.najda.gateway.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import reactor.core.publisher.Mono;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Sécurité de la Gateway (dossier technique 4.3) : la Gateway est un « OAuth2 Resource Server ».
 * Elle vérifie la signature (clés publiques de Keycloak) et l'expiration du jeton JWT de chaque requête,
 * puis transmet la requête au service avec son en-tête Authorization.
 * Le contrôle fin des rôles (qui a le droit de faire quoi) est fait par chaque microservice.
 *
 * Avec najda.security.enabled=false, la Gateway laisse tout passer (développement sans Keycloak).
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    @Value("${najda.security.enabled:true}")
    private boolean securityEnabled;

    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http) {
        // API sans session ni formulaire : le jeton suffit, la protection CSRF ne sert pas
        http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable);

        if (!securityEnabled) {
            http.authorizeExchange(exchanges -> exchanges.anyExchange().permitAll());
            return http.build();
        }

        http.authorizeExchange(exchanges -> exchanges
                        .pathMatchers(HttpMethod.OPTIONS).permitAll()
                        .pathMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        // WebSocket du suivi en direct : un navigateur ne peut pas y ajouter l'en-tête Authorization
                        // (à protéger plus tard avec un jeton dans l'URL)
                        .pathMatchers("/ws/**").permitAll()
                        .anyExchange().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakRoles())));
        return http.build();
    }

    /** Rôles Keycloak (claim realm_access.roles) transformés en ROLE_FAMILY, ROLE_ADMIN… pour Spring */
    private static Converter<Jwt, Mono<AbstractAuthenticationToken>> keycloakRoles() {
        Converter<Jwt, AbstractAuthenticationToken> converter = jwt -> {
            Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
            Object roles = realmAccess == null ? null : realmAccess.get("roles");
            List<GrantedAuthority> authorities = roles instanceof Collection<?> list
                    ? list.stream().map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role)).toList()
                    : List.of();
            return new JwtAuthenticationToken(jwt, authorities, jwt.getClaimAsString("preferred_username"));
        };
        return new ReactiveJwtAuthenticationConverterAdapter(converter);
    }
}
