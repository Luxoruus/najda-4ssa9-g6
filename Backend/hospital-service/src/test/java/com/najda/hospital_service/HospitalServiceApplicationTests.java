package com.najda.hospital_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

// La lecture périodique des signes vitaux est coupée pendant les tests
@SpringBootTest(properties = "hospital.vitals.enabled=false")
class HospitalServiceApplicationTests {

	@Test
	void contextLoads() {
	}

}
