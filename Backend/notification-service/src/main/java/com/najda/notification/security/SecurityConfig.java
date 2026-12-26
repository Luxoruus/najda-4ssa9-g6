package com.najda.notification.security;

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
 * - lire ses notifications et les marquer comme lues : tous les roles humains
 *   (une famille ou une personne agee ne voit que les messages FAMILY de son patient, voir PatientAccess) ;
 * - notifications d'un incident : le personnel (OPERATOR, PARAMEDIC, HOSPITAL) et ADMIN ;
 * - consulter les modeles : OPERATOR et ADMIN ; les creer ou les modifier : ADMIN.
 *
 * Les evenements RabbitMQ ne passent pas par HTTP : ils ne sont pas concernes.
 * Avec najda.security.enabled=false, tout est ouvert (developpement sans Keycloak).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private static final String[] HUMAN_ROLES = {"ELDER", "FAMILY", "OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN"};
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
                        .requestMatchers(HttpMethod.GET, "/api/v1/notifications/templates/**").hasAnyRole("OPERATOR", "ADMIN")
                        .requestMatchers("/api/v1/notifications/templates/**").hasRole("ADMIN")
                        .requestMatchers("/api/v1/notifications/incident/**").hasAnyRole(STAFF)
                        .requestMatchers("/api/v1/notifications/**").hasAnyRole(HUMAN_ROLES)
                        .anyRequest().authenticated())
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(jwt -> jwt.jwtAuthenticationConverter(keycloakRoles())));
        return http.build();
    }

    /** Roles Keycloak (claim realm_access.roles) transformes en ROLE_FAMILY, ROLE_ADMIN... pour Spring */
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
