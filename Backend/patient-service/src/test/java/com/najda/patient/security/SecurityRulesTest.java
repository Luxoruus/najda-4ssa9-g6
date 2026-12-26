package com.najda.patient.security;

import com.najda.patient.controller.ContactUrgenceController;
import com.najda.patient.controller.DossierMedicalController;
import com.najda.patient.controller.PatientController;
import com.najda.patient.controller.UserController;
import com.najda.patient.exception.GlobalExceptionHandler;
import com.najda.patient.service.ContactUrgenceService;
import com.najda.patient.service.DossierMedicalService;
import com.najda.patient.service.PatientService;
import com.najda.patient.service.UserService;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;

/**
 * Règles de SecurityConfig et de PatientAccess, avec de faux jetons Keycloak :
 * ni Keycloak ni MySQL ne sont nécessaires (les services sont simulés).
 * On vérifie seulement qui reçoit 401 (pas de jeton), 403 (pas le droit) ou passe (200 / 204).
 */
class SecurityRulesTest {

    private static MockMvc securedMvc;
    private static MockMvc openMvc;

    // --- Sans jeton ---

    @Test
    void sansJeton_401() throws Exception {
        assertEquals(401, status(get("/api/patients/1")));
        assertEquals(401, status(get("/api/patients/1/medical-record")));
        assertEquals(401, status(get("/api/users")));
    }

    @Test
    void jetonInvalide_401() throws Exception {
        assertEquals(401, status(get("/api/patients/1").header("Authorization", "Bearer faux-jeton")));
    }

    @Test
    void santeEtSwagger_sansJeton() throws Exception {
        // 404 ici car Actuator et Swagger ne sont pas chargés dans ce test : la sécurité a laissé passer
        assertEquals(404, status(get("/actuator/health")));
        assertEquals(404, status(get("/v3/api-docs")));
    }

    // --- Famille et personne âgée : limitées à leur patient ---

    @Test
    void famille_voitSonPatient() throws Exception {
        assertEquals(200, status(get("/api/patients/1").with(user("FAMILY", "1"))));
        assertEquals(200, status(get("/api/patients/1/medical-record").with(user("FAMILY", "1"))));
        assertEquals(200, status(get("/api/patients/1/emergency-contacts").with(user("ELDER", 1))));
    }

    @Test
    void famille_autrePatient_403() throws Exception {
        assertEquals(403, status(get("/api/patients/2").with(user("FAMILY", "1"))));
        assertEquals(403, status(get("/api/patients/2/medical-record").with(user("FAMILY", "1"))));
        assertEquals(403, status(get("/api/patients/2/emergency-contacts/3").with(user("ELDER", "1"))));
    }

    @Test
    void famille_niListeNiRecherche_403() throws Exception {
        assertEquals(403, status(get("/api/patients").with(user("FAMILY", "1"))));
        assertEquals(403, status(get("/api/patients/search").param("q", "ben").with(user("FAMILY", "1"))));
    }

    @Test
    void personneAgee_sansPatientId_403() throws Exception {
        assertEquals(403, status(get("/api/patients/1").with(user("ELDER", null))));
    }

    @Test
    void famille_neModifiePas_403() throws Exception {
        assertEquals(403, status(put("/api/patients/1/medical-record").with(user("FAMILY", "1"))
                .contentType(MediaType.APPLICATION_JSON).content("{\"groupeSanguin\":\"A+\"}")));
        assertEquals(403, status(delete("/api/patients/1/emergency-contacts/3").with(user("FAMILY", "1"))));
    }

    // --- Personnel : voit tous les patients, ne modifie rien ---

    @Test
    void personnel_voitTousLesPatients() throws Exception {
        assertEquals(200, status(get("/api/patients/2/medical-record").with(user("PARAMEDIC", null))));
        assertEquals(200, status(get("/api/patients").with(user("OPERATOR", null))));
        assertEquals(200, status(get("/api/patients/search").param("q", "ben").with(user("HOSPITAL", null))));
    }

    @Test
    void seulAdmin_modifie() throws Exception {
        assertEquals(403, status(delete("/api/patients/1").with(user("OPERATOR", null))));
        assertEquals(204, status(delete("/api/patients/1").with(user("ADMIN", null))));
    }

    @Test
    void comptesUtilisateurs_reservesAdmin() throws Exception {
        assertEquals(403, status(get("/api/users").with(user("PARAMEDIC", null))));
        assertEquals(200, status(get("/api/users").with(user("ADMIN", null))));
    }

    @Test
    void montre_refusee() throws Exception {
        assertEquals(403, status(get("/api/patients/1").with(user("DEVICE", null))));
    }

    // --- Conversion des rôles Keycloak et mode sans sécurité ---

    @Test
    void rolesKeycloak_convertisEnRolesSpring() {
        Jwt token = Jwt.withTokenValue("jeton").header("alg", "none")
                .claim("realm_access", Map.of("roles", List.of("FAMILY", "default-roles-najda")))
                .claim("preferred_username", "famille")
                .build();

        AbstractAuthenticationToken authentication = SecurityConfig.keycloakRoles().convert(token);

        List<String> roles = authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).toList();
        assertTrue(roles.contains("ROLE_FAMILY"));
        assertEquals("famille", authentication.getName());
    }

    @Test
    void securiteDesactivee_toutEstOuvert() throws Exception {
        assertEquals(200, openMvc().perform(get("/api/patients/1")).andReturn().getResponse().getStatus());
    }

    // --- Outils ---

    /** Faux jeton Keycloak : un rôle et, pour une famille ou une personne âgée, son patient_id */
    private static JwtRequestPostProcessor user(String role, Object patientId) {
        return jwt().jwt(token -> {
                    if (patientId != null) {
                        token.claim("patient_id", patientId);
                    }
                })
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static int status(MockHttpServletRequestBuilder request) throws Exception {
        return securedMvc().perform(request).andReturn().getResponse().getStatus();
    }

    private static MockMvc securedMvc() {
        if (securedMvc == null) {
            securedMvc = mockMvc(true);
        }
        return securedMvc;
    }

    private static MockMvc openMvc() {
        if (openMvc == null) {
            openMvc = mockMvc(false);
        }
        return openMvc;
    }

    private static MockMvc mockMvc(boolean securityEnabled) {
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test",
                Map.of("najda.security.enabled", String.valueOf(securityEnabled))));
        context.register(TestConfig.class);
        context.refresh();
        return MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
    }

    /** Contrôleurs réels + sécurité réelle ; services simulés ; décodeur qui refuse tout vrai jeton */
    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, PatientAccess.class, PatientAccessInterceptor.class, WebMvcConfig.class,
            GlobalExceptionHandler.class, PatientController.class, DossierMedicalController.class,
            ContactUrgenceController.class, UserController.class})
    static class TestConfig {

        @Bean
        PatientService patientService() {
            return Mockito.mock(PatientService.class);
        }

        @Bean
        DossierMedicalService dossierMedicalService() {
            return Mockito.mock(DossierMedicalService.class);
        }

        @Bean
        ContactUrgenceService contactUrgenceService() {
            return Mockito.mock(ContactUrgenceService.class);
        }

        @Bean
        UserService userService() {
            return Mockito.mock(UserService.class);
        }

        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                throw new BadJwtException("Jeton de test refusé");
            };
        }
    }
}
