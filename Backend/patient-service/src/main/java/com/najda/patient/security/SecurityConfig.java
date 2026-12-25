package com.najda.patient.security;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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
 * Sécurité du service (Keycloak, realm najda), sur le modèle de la Gateway et de Health Monitoring.
 * Le service est un « OAuth2 Resource Server » : il vérifie le jeton JWT de chaque requête
 * (signature avec les clés publiques de Keycloak, expiration, émetteur) puis contrôle les rôles.
 *
 * Qui peut faire quoi :
 * - lire une fiche, un dossier médical, des contacts d'urgence : tous les rôles humains
 *   (une famille ou une personne âgée est en plus limitée à SON patient, voir PatientAccess) ;
 * - lister ou rechercher les patients : le personnel (opérateur, ambulancier, hôpital) et l'administrateur ;
 * - créer, modifier, supprimer (patients, dossiers, contacts) : l'administrateur ;
 * - comptes utilisateurs (/api/users) : l'administrateur.
 *
 * Avec najda.security.enabled=false, tout est ouvert (développement sans Keycloak).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final Logger log = LoggerFactory.getLogger(SecurityConfig.class);

    /** Rôles des personnes (DEVICE = montres connectées, elles n'ont rien à lire ici) */
    private static final String[] HUMAN_ROLES = {"ELDER", "FAMILY", "OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN"};
    /** Personnel et administrateur : voient tous les patients */
    private static final String[] STAFF_ROLES = {"OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN"};

    @Value("${najda.security.enabled:true}")
    private boolean securityEnabled;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // API sans session ni formulaire : le jeton suffit, la protection CSRF ne sert pas
        http.csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!securityEnabled) {
            log.warn("Sécurité désactivée (najda.security.enabled=false) : toutes les requêtes sont acceptées sans jeton");
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        http.authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/api/users/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/patients", "/api/patients/search").hasAnyRole(STAFF_ROLES)
                        .requestMatchers(HttpMethod.GET, "/api/patients/**").hasAnyRole(HUMAN_ROLES)
                        // tout le reste de /api/patients modifie des données
                        .requestMatchers("/api/patients/**").hasRole("ADMIN")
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
}
