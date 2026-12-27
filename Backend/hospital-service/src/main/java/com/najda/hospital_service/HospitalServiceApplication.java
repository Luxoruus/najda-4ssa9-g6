package com.najda.hospital_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.scheduling.annotation.EnableScheduling;

// @EnableScheduling : active les tâches planifiées (relais de l'outbox, signes vitaux)
// @EnableFeignClients : active les clients REST Feign (package client)
@SpringBootApplication
@EnableScheduling
@EnableFeignClients
public class HospitalServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(HospitalServiceApplication.class, args);
	}

}
