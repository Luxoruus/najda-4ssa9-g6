package com.najda.healthmonitoring.security;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Sécurité du service (Keycloak, realm najda).
 *
 * Qui peut faire quoi :
 * - lire les mesures, alertes, appareils et seuils : tous les rôles humains
 *   (une famille ou une personne âgée est en plus limitée à son patient, voir PatientAccess) ;
 * - envoyer une mesure : une montre (DEVICE) ou un administrateur ;
 * - déclencher un SOS : la personne âgée (ELDER) ou un administrateur ;
 * - gérer appareils, seuils et simulateur : l'administrateur (ADMIN).
 *
 * Avec najda.security.enabled=false, tout est ouvert (développement sans Keycloak).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] HUMAN_ROLES = {"ELDER", "FAMILY", "OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN"};

    @Value("${najda.security.enabled:true}")
    private boolean securityEnabled;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // API sans session ni formulaire : le jeton suffit, la protection CSRF ne sert pas
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!securityEnabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/v1/measurements").hasAnyRole("DEVICE", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/sos").hasAnyRole("ELDER", "ADMIN")
                        .requestMatchers("/api/v1/simulator/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/**").hasAnyRole(HUMAN_ROLES)
                        // tout le reste de l'API modifie des données : appareils, seuils, suppressions
                        .requestMatchers("/api/v1/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakRoles())));
        return http.build();
    }

    /** Rôles Keycloak (claim realm_access.roles) transformés en ROLE_FAMILY, ROLE_ADMIN… pour Spring */
    static Converter<Jwt, AbstractAuthenticationToken> keycloakRoles() {
        return jwt -> {
            Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
            Object roles = realmAccess == null ? null : realmAccess.get("roles");
            List<GrantedAuthority> authorities = roles instanceof Collection<?> list
                    ? list.stream().map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role)).toList()
                    : List.of();
            return new JwtAuthenticationToken(jwt, authorities, jwt.getClaimAsString("preferred_username"));
        };
    }

    /** OpenFeign : le jeton de l'utilisateur est transmis au service appelé (Patient) — dossier technique 4.3 */
    @Bean
    public RequestInterceptor bearerTokenRelay() {
        return template -> {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken token) {
                template.header("Authorization", "Bearer " + token.getToken().getTokenValue());
            }
        };
    }
}
