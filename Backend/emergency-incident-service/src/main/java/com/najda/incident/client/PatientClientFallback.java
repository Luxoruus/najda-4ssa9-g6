package com.najda.incident.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import com.najda.incident.dto.MedicalRecordDto;

/**
 * Patient indisponible : l'urgence n'est pas bloquee.
 * L'incident est cree avec un dossier medical marque « non disponible ».
 */
@Component
public class PatientClientFallback implements PatientClient {

    private static final Logger log = LoggerFactory.getLogger(PatientClientFallback.class);

    @Override
    public MedicalRecordDto getMedicalRecord(Long patientId) {
        log.warn("Patient Service indisponible : dossier medical du patient {} non recupere", patientId);
        return null;
    }
}
