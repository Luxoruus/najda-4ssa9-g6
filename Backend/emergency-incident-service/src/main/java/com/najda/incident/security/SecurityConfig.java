package com.najda.incident.security;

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
 * Securite du service (Keycloak, realm najda) : le service verifie lui-meme le jeton JWT
 * transmis par la Gateway et controle les roles.
 *
 * Qui peut faire quoi :
 * - consulter incidents, historique et alertes : le personnel (OPERATOR, PARAMEDIC, HOSPITAL) et ADMIN ;
 * - repondre « je vais bien » a une alerte en attente : la personne agee (ELDER) ou sa famille (FAMILY),
 *   seulement pour leur patient (voir PatientAccess), ainsi que l'operateur ;
 * - creer, confirmer, annuler, cloturer, changer la priorite : OPERATOR et ADMIN.
 *
 * Les evenements RabbitMQ ne passent pas par HTTP : ils ne sont pas concernes.
 * Avec najda.security.enabled=false, tout est ouvert (developpement sans Keycloak, profil h2).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] STAFF = {"OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN"};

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
                        .requestMatchers(HttpMethod.POST, "/api/v1/alerts/*/cancel")
                            .hasAnyRole("ELDER", "FAMILY", "OPERATOR", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/v1/**").hasAnyRole(STAFF)
                        // tout le reste modifie un incident ou une alerte
                        .requestMatchers("/api/v1/**").hasAnyRole("OPERATOR", "ADMIN")
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakRoles())));
        return http.build();
    }

    /** Roles Keycloak (claim realm_access.roles) transformes en ROLE_OPERATOR, ROLE_ADMIN... pour Spring */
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
