package com.najda.hospital_service.security;

import com.najda.hospital_service.controller.BedAvailabilityController;
import com.najda.hospital_service.controller.EmergencyArrivalController;
import com.najda.hospital_service.controller.EquipmentController;
import com.najda.hospital_service.controller.HospitalController;
import com.najda.hospital_service.controller.MedicalRecordTransferController;
import com.najda.hospital_service.dto.HospitalResponse;
import com.najda.hospital_service.exception.GlobalExceptionHandler;
import com.najda.hospital_service.service.BedAvailabilityService;
import com.najda.hospital_service.service.EmergencyArrivalService;
import com.najda.hospital_service.service.EquipmentService;
import com.najda.hospital_service.service.HospitalService;
import com.najda.hospital_service.service.MedicalRecordTransferService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockServletContext;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.support.AnnotationConfigWebApplicationContext;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/**
 * Règles de SecurityConfig sur les vrais contrôleurs, avec de faux jetons et des services simulés :
 * ni Keycloak ni MySQL ne sont nécessaires.
 */
class SecurityConfigTest {

    // Corps JSON unique, valable pour toutes les écritures (les champs en trop sont ignorés)
    private static final String BODY = """
            {"name":"Hôpital test","latitude":36.8,"longitude":10.1,"emergencyService":true,
             "specialtyCode":"TRAUMA","availableBeds":3,"status":"ARRIVED",
             "patientId":1,"incidentId":2,"recordReference":"DOSSIER-1"}
            """;

    private static AnnotationConfigWebApplicationContext securedContext;
    private static AnnotationConfigWebApplicationContext openContext;
    private static MockMvc secured;
    private static MockMvc open;

    @BeforeAll
    static void demarrer() {
        securedContext = context(Map.of("najda.security.enabled", "true"));
        openContext = context(Map.of("najda.security.enabled", "false"));
        secured = MockMvcBuilders.webAppContextSetup(securedContext).apply(springSecurity()).build();
        open = MockMvcBuilders.webAppContextSetup(openContext).apply(springSecurity()).build();
    }

    @AfterAll
    static void arreter() {
        securedContext.close();
        openContext.close();
    }

    // Toutes les URL des contrôleurs : code en cas de succès, puis rôles autorisés
    @ParameterizedTest(name = "{0} {1}")
    @DisplayName("Chaque URL : ouverte si désactivée ; si activée, 401 sans jeton, 403 ou succès selon le rôle")
    @CsvSource({
            "GET,    /api/hospitals,                             200, OPERATOR PARAMEDIC HOSPITAL ADMIN",
            "GET,    /api/hospitals/nearest?lat=36.8&lng=10.1,   200, OPERATOR PARAMEDIC HOSPITAL ADMIN",
            "GET,    /api/hospitals/1,                           200, OPERATOR PARAMEDIC HOSPITAL ADMIN",
            "GET,    /api/hospitals/1/beds,                      200, OPERATOR PARAMEDIC HOSPITAL ADMIN",
            "GET,    /api/hospitals/1/arrivals,                  200, OPERATOR PARAMEDIC HOSPITAL ADMIN",
            "GET,    /api/hospitals/1/equipment,                 200, OPERATOR PARAMEDIC HOSPITAL ADMIN",
            "PATCH,  /api/hospitals/1/beds,                      200, HOSPITAL ADMIN",
            "PATCH,  /api/hospitals/1/arrivals/2/status,         200, HOSPITAL ADMIN",
            "PATCH,  /api/hospitals/1/equipment/2,               200, HOSPITAL ADMIN",
            "POST,   /api/hospitals/1/ehr,                       201, OPERATOR HOSPITAL ADMIN",
            "POST,   /api/hospitals,                             201, ADMIN",
            "PUT,    /api/hospitals/1,                           200, ADMIN",
            "DELETE, /api/hospitals/1,                           204, ADMIN"
    })
    void reglesParUrl(String method, String url, int success, String allowedRoles) throws Exception {
        assertThat(status(open, method, url, null)).as("sécurité désactivée").isEqualTo(success);
        assertThat(status(secured, method, url, null)).as("sans jeton").isEqualTo(401);

        List<String> allowed = List.of(allowedRoles.split(" "));
        for (String role : List.of("ELDER", "FAMILY", "OPERATOR", "PARAMEDIC", "HOSPITAL", "ADMIN")) {
            assertThat(status(secured, method, url, role)).as("rôle " + role)
                    .isEqualTo(allowed.contains(role) ? success : 403);
        }
    }

    @Test
    @DisplayName("Activée : jeton invalide refusé (401)")
    void jetonInvalide() throws Exception {
        assertThat(status(secured, "GET", "/api/hospitals", "invalide")).isEqualTo(401);
    }

    @Test
    @DisplayName("Désactivée : un jeton invalide est ignoré, pas refusé")
    void desactivee_jetonIgnore() throws Exception {
        assertThat(status(open, "GET", "/api/hospitals", "invalide")).isEqualTo(200);
    }

    @ParameterizedTest
    @DisplayName("Activée : santé et Swagger sans jeton")
    @CsvSource({"/actuator/health", "/actuator/health/liveness", "/actuator/info",
            "/v3/api-docs", "/v3/api-docs/swagger-config", "/swagger-ui/index.html", "/swagger-ui.html"})
    void cheminsPublics(String url) throws Exception {
        // 404 : Actuator et Swagger ne sont pas chargés dans ce test, mais la sécurité a laissé passer
        assertThat(status(secured, "GET", url, null)).isEqualTo(404);
    }

    @Test
    @DisplayName("Activée : toute autre URL demande un jeton, quel que soit le rôle")
    void autresUrl() throws Exception {
        assertThat(status(secured, "GET", "/autre", null)).isEqualTo(401);
        assertThat(status(secured, "GET", "/autre", "FAMILY")).isEqualTo(404);
    }

    @Test
    @DisplayName("Interrupteur absent : sécurité activée par défaut")
    void activeeParDefaut() throws Exception {
        try (AnnotationConfigWebApplicationContext context = context(Map.of())) {
            MockMvc mvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
            assertThat(status(mvc, "GET", "/api/hospitals", null)).isEqualTo(401);
            assertThat(status(mvc, "GET", "/api/hospitals", "HOSPITAL")).isEqualTo(200);
        }
    }

    @Test
    @DisplayName("Convertisseur : realm_access.roles devient ROLE_xxx")
    void convertisseur_roles() {
        AbstractAuthenticationToken authentication = SecurityConfig.keycloakRoles().convert(
                Jwt.withTokenValue("jeton").header("alg", "none")
                        .claim("realm_access", Map.of("roles", List.of("HOSPITAL", "ADMIN")))
                        .claim("preferred_username", "hopital").build());

        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .contains("ROLE_HOSPITAL", "ROLE_ADMIN");
        assertThat(authentication.getName()).isEqualTo("hopital");
    }

    @Test
    @DisplayName("Convertisseur : jeton sans realm_access, aucun rôle et aucune erreur")
    void convertisseur_sansRoles() {
        AbstractAuthenticationToken authentication = SecurityConfig.keycloakRoles().convert(
                Jwt.withTokenValue("jeton").header("alg", "none").claim("sub", "123").build());

        assertThat(authentication.getAuthorities()).extracting(GrantedAuthority::getAuthority)
                .noneMatch(authority -> authority.startsWith("ROLE_"));
    }

    // --- Outils ---

    // Envoie la requête. Le faux jeton est simplement le nom du rôle (voir jwtDecoder plus bas).
    private static int status(MockMvc mvc, String method, String url, String token) throws Exception {
        MockHttpServletRequestBuilder request = request(HttpMethod.valueOf(method), url);
        if (!"GET".equals(method)) {
            request.contentType(MediaType.APPLICATION_JSON).content(BODY);
        }
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return mvc.perform(request).andReturn().getResponse().getStatus();
    }

    private static AnnotationConfigWebApplicationContext context(Map<String, Object> properties) {
        AnnotationConfigWebApplicationContext context = new AnnotationConfigWebApplicationContext();
        context.setServletContext(new MockServletContext());
        context.getEnvironment().getPropertySources().addFirst(new MapPropertySource("test", properties));
        context.register(TestApp.class);
        context.refresh();
        return context;
    }

    // Vrais contrôleurs et vraie sécurité, services simulés
    @Configuration
    @EnableWebMvc
    @Import({SecurityConfig.class, GlobalExceptionHandler.class, HospitalController.class,
            BedAvailabilityController.class, EmergencyArrivalController.class,
            EquipmentController.class, MedicalRecordTransferController.class})
    static class TestApp {

        @Bean
        HospitalService hospitalService() {
            HospitalService service = mock(HospitalService.class);
            when(service.create(any())).thenReturn(
                    new HospitalResponse(5L, "Hôpital test", null, null, 36.8, 10.1, true));
            return service;
        }

        @Bean
        BedAvailabilityService bedAvailabilityService() {
            return mock(BedAvailabilityService.class);
        }

        @Bean
        EmergencyArrivalService emergencyArrivalService() {
            return mock(EmergencyArrivalService.class);
        }

        @Bean
        EquipmentService equipmentService() {
            return mock(EquipmentService.class);
        }

        @Bean
        MedicalRecordTransferService medicalRecordTransferService() {
            return mock(MedicalRecordTransferService.class);
        }

        // Faux décodeur : le texte du jeton devient le rôle Keycloak, "invalide" est refusé
        @Bean
        JwtDecoder jwtDecoder() {
            return token -> {
                if ("invalide".equals(token)) {
                    throw new BadJwtException("Jeton de test refusé");
                }
                return Jwt.withTokenValue(token).header("alg", "none")
                        .claim("realm_access", Map.of("roles", List.of(token)))
                        .claim("preferred_username", "test").build();
            };
        }
    }
}
