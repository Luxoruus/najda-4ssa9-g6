package com.najda.hospital_service.security;

import lombok.extern.slf4j.Slf4j;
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
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Sécurité du service (Keycloak, realm najda), sur le modèle du service Patient.
 * Le service est un "OAuth2 Resource Server" : il vérifie le jeton JWT de chaque requête
 * (signature, expiration, émetteur), puis contrôle les rôles.
 *
 * Éteinte par défaut (najda.security.enabled=false) : Dispatch appelle encore ce service sans jeton.
 *
 * Limite : un utilisateur HOSPITAL n'est pas limité à son propre hôpital.
 */
@Slf4j
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    // Lecture : tout le personnel et l'administrateur (pas ELDER ni FAMILY)
    private static final String[] READ_ROLES = {"OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN"};
    // Mise à jour des lits, des arrivées et des équipements
    private static final String[] UPDATE_ROLES = {"HOSPITAL", "ADMIN"};
    // Transmission d'un dossier médical
    private static final String[] EHR_ROLES = {"OPERATOR", "HOSPITAL", "ADMIN"};

    @Value("${najda.security.enabled:false}")
    private boolean securityEnabled;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // API sans session ni formulaire : le jeton suffit, la protection CSRF ne sert pas
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!securityEnabled) {
            log.warn("Sécurité désactivée (najda.security.enabled=false) : "
                    + "toutes les requêtes sont acceptées sans jeton");
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        // Les règles sont lues dans l'ordre : la première qui correspond s'applique
        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/hospitals/**").hasAnyRole(READ_ROLES)
                        .requestMatchers(HttpMethod.PATCH,
                                "/api/hospitals/*/beds",
                                "/api/hospitals/*/arrivals/*/status",
                                "/api/hospitals/*/equipment/*").hasAnyRole(UPDATE_ROLES)
                        .requestMatchers(HttpMethod.POST, "/api/hospitals/*/ehr").hasAnyRole(EHR_ROLES)
                        // Toute autre écriture : création, modification et suppression d'un hôpital
                        .requestMatchers("/api/hospitals/**").hasRole("ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakRoles())));
        return http.build();
    }

    // Rôles Keycloak (claim realm_access.roles) transformés en ROLE_HOSPITAL, ROLE_ADMIN... pour Spring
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
}
