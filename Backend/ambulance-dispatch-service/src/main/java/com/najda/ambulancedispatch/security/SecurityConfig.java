package com.najda.ambulancedispatch.security;

import feign.RequestInterceptor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.Customizer;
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
 * Securite du microservice Ambulance & Dispatch (Keycloak, realm najda).
 *
 * - Securite externe/interne : validation du JWT Keycloak + controle des roles par endpoint (RBAC).
 * - Securite inter-microservices : relais automatique du Bearer JWT dans les appels OpenFeign
 *   vers hospital-service et patient-service.
 * - Avec najda.security.enabled=false, tout est ouvert (profil dev / tests).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] ALL_HUMAN_ROLES = {"ELDER", "FAMILY", "OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN"};

    @Value("${najda.security.enabled:true}")
    private boolean securityEnabled;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        // API REST stateless : le JWT suffit, pas de session ni de CSRF
        http.cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS));

        if (!securityEnabled) {
            http.authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
            return http.build();
        }

        // IMPORTANT : l'ordre compte ! Les regles les plus precises doivent etre AVANT les regles generales /**
        http.authorizeHttpRequests(auth -> auth
                        // Pre-requetes CORS + endpoints techniques (Actuator & Swagger)
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        .requestMatchers("/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()

                        // 1. Ambulances
                        .requestMatchers(HttpMethod.GET, "/api/v1/ambulances/**")
                        .hasAnyRole("OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/ambulances/*/status", "/api/v1/ambulances/*/location")
                        .hasAnyRole("PARAMEDIC", "OPERATOR", "ADMIN")
                        .requestMatchers("/api/v1/ambulances/**")
                        .hasRole("ADMIN")

                        // 2. Equipages (Crews)
                        .requestMatchers(HttpMethod.GET, "/api/v1/crews/**")
                        .hasAnyRole("OPERATOR", "PARAMEDIC", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/crews/*/activation")
                        .hasAnyRole("PARAMEDIC", "OPERATOR", "ADMIN")
                        .requestMatchers("/api/v1/crews/**")
                        .hasRole("ADMIN")

                        // 3. Dispatches / Missions
                        // (regle /patient/** AVANT GET /api/v1/dispatches/** pour autoriser ELDER et FAMILY)
                        .requestMatchers(HttpMethod.GET, "/api/v1/dispatches/patient/**")
                        .hasAnyRole(ALL_HUMAN_ROLES)
                        .requestMatchers(HttpMethod.GET, "/api/v1/dispatches/current")
                        .hasAnyRole("PARAMEDIC", "OPERATOR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/dispatches/**")
                        .hasAnyRole("OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/dispatches/*/status")
                        .hasAnyRole("PARAMEDIC", "OPERATOR", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/dispatches", "/api/v1/dispatches/auto", "/api/v1/dispatches/*/cancel")
                        .hasAnyRole("OPERATOR", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/v1/dispatches/*/reassign/*")
                        .hasAnyRole("OPERATOR", "ADMIN")

                        // 4. Events (Outbox & simulations)
                        .requestMatchers(HttpMethod.GET, "/api/v1/events/outbox")
                        .hasAnyRole("OPERATOR", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/v1/events/simulate/**")
                        .hasAnyRole("OPERATOR", "ADMIN")

                        // Tout le reste exige au minimum un JWT valide
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakRoles())));

        return http.build();
    }

    /** Convertit realm_access.roles du JWT Keycloak en ROLE_OPERATOR, ROLE_PARAMEDIC, ROLE_ADMIN... */
    static Converter<Jwt, AbstractAuthenticationToken> keycloakRoles() {
        return jwt -> {
            Map<String, Object> realmAccess = jwt.getClaimAsMap("realm_access");
            Object roles = realmAccess == null ? null : realmAccess.get("roles");
            List<GrantedAuthority> authorities = roles instanceof Collection<?> list
                    ? list.stream()
                    .map(role -> (GrantedAuthority) new SimpleGrantedAuthority("ROLE_" + role))
                    .toList()
                    : List.of();
            return new JwtAuthenticationToken(jwt, authorities, jwt.getClaimAsString("preferred_username"));
        };
    }

    /** OpenFeign : relaie le jeton JWT de l'utilisateur vers hospital-service et patient-service */
    @Bean
    public RequestInterceptor bearerTokenRelay() {
        return template -> {
            if (template.headers().containsKey("Authorization")) {
                return;
            }
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication instanceof JwtAuthenticationToken token) {
                template.header("Authorization", "Bearer " + token.getToken().getTokenValue());
            }
        };
    }
}