package com.najda.healthmonitoring.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * Appel synchrone (OpenFeign) vers le Patient Service, résolu par son nom dans Eureka.
 * Utilisé uniquement à l'enregistrement d'un appareil, jamais pendant le traitement d'une mesure.
 */
@FeignClient(name = "patient-service")
public interface PatientClient {

    @GetMapping("/api/patients/{id}")
    PatientSummary getPatient(@PathVariable("id") Long id);
}
