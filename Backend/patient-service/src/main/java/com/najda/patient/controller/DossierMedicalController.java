package com.najda.patient.controller;

import com.najda.patient.dto.DossierMedicalRequest;
import com.najda.patient.dto.DossierMedicalResponse;
import com.najda.patient.service.DossierMedicalService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

// Dossier médical d'un patient. GET est appelé par Incident (Khouloud) et Dispatch (Meriem) via Feign.
@RestController
@RequestMapping("/api/patients/{patientId}/medical-record")
public class DossierMedicalController {

    private final DossierMedicalService dossierMedicalService;

    public DossierMedicalController(DossierMedicalService dossierMedicalService) {
        this.dossierMedicalService = dossierMedicalService;
    }

    // GET /api/patients/1/medical-record -> 200, ou 404 (patient ou dossier absent)
    @GetMapping
    public DossierMedicalResponse findByPatientId(@PathVariable("patientId") Long patientId) {
        return dossierMedicalService.findByPatientId(patientId);
    }

    // PUT /api/patients/1/medical-record -> 201 (créé), 200 (modifié), 400 ou 404
    @PutMapping
    public ResponseEntity<DossierMedicalResponse> createOrUpdate(@PathVariable("patientId") Long patientId,
                                                                 @Valid @RequestBody DossierMedicalRequest request) {
        DossierMedicalService.Resultat resultat = dossierMedicalService.createOrUpdate(patientId, request);
        HttpStatus status = resultat.cree() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(resultat.dossier());
    }

    // DELETE /api/patients/1/medical-record -> 204 ou 404
    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable("patientId") Long patientId) {
        dossierMedicalService.delete(patientId);
    }
}
