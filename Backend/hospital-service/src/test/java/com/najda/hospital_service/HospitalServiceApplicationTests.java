package com.najda.hospital_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// La lecture périodique des signes vitaux et la sécurité sont coupées : le test se passe de Keycloak
@SpringBootTest(properties = {"hospital.vitals.enabled=false", "najda.security.enabled=false"})
class HospitalServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
