package com.najda.ambulancedispatch.client;

import com.najda.ambulancedispatch.client.dto.MedicalRecordExternalDto;
import com.najda.ambulancedispatch.client.dto.PatientExternalDto;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

@FeignClient(
        name = "patient-service",
        url = "${najda.services.patient-url:}",
        configuration = PatientFeignConfig.class
)
public interface PatientClient {

    @GetMapping("/api/patients/{id}")
    PatientExternalDto getPatientById(@PathVariable("id") Long id);

    @GetMapping("/api/patients/{id}/medical-record")
    MedicalRecordExternalDto getMedicalRecord(@PathVariable("id") Long id);
}
