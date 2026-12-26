package com.najda.incident.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.najda.incident.dto.MedicalRecordDto;

/** Appel synchrone vers Patient Service (resolu par Eureka), avec le jeton du compte de service. */
@FeignClient(name = "patient-service", fallback = PatientClientFallback.class, configuration = PatientFeignConfig.class)
public interface PatientClient {

    @GetMapping("/api/patients/{id}/medical-record")
    MedicalRecordDto getMedicalRecord(@PathVariable("id") Long patientId);
}
