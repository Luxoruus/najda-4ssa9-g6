package com.najda.healthmonitoring.service;

import com.najda.healthmonitoring.client.PatientClient;
import com.najda.healthmonitoring.exception.ResourceNotFoundException;
import feign.FeignException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

/**
 * Vérifie qu'un patient existe avant de lui rattacher un appareil.
 * - Patient introuvable (404) : l'enregistrement est refusé.
 * - Patient Service indisponible : on laisse passer avec un avertissement (repli),
 *   car l'enregistrement d'un appareil n'est pas sur le chemin critique d'une urgence.
 */
@Service
@Slf4j
public class PatientVerifier {

    private final PatientClient patientClient;
    private final boolean enabled;

    public PatientVerifier(PatientClient patientClient,
                           @Value("${najda.patient-check.enabled:true}") boolean enabled) {
        this.patientClient = patientClient;
        this.enabled = enabled;
    }

    public void verifyExists(Long patientId) {
        if (!enabled) {
            return;
        }
        try {
            patientClient.getPatient(patientId);
        } catch (FeignException.NotFound ex) {
            throw new ResourceNotFoundException("Patient introuvable : " + patientId);
        } catch (Exception ex) {
            log.warn("Patient Service indisponible, vérification du patient {} ignorée : {}", patientId, ex.getMessage());
        }
    }
}
