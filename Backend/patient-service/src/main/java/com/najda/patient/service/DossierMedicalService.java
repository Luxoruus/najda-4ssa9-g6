package com.najda.patient.service;

import com.najda.patient.dto.DossierMedicalRequest;
import com.najda.patient.dto.DossierMedicalResponse;
import com.najda.patient.entity.DossierMedical;
import com.najda.patient.exception.ResourceNotFoundException;
import com.najda.patient.repository.DossierMedicalRepository;
import com.najda.patient.repository.PatientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

@Service
@Transactional
public class DossierMedicalService {

    private final DossierMedicalRepository dossierRepository;
    private final PatientRepository patientRepository;

    public DossierMedicalService(DossierMedicalRepository dossierRepository,
                                 PatientRepository patientRepository) {
        this.dossierRepository = dossierRepository;
        this.patientRepository = patientRepository;
    }

    // Résultat d'un PUT : le dossier, et s'il vient d'être créé (201) ou seulement modifié (200).
    public record Resultat(DossierMedicalResponse dossier, boolean cree) {
    }

    @Transactional(readOnly = true)
    public DossierMedicalResponse findByPatientId(Long patientId) {
        verifierPatient(patientId);
        return dossierRepository.findById(patientId)
                .map(DossierMedicalResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun dossier médical pour le patient " + patientId));
    }

    public Resultat createOrUpdate(Long patientId, DossierMedicalRequest request) {
        verifierPatient(patientId);
        Optional<DossierMedical> existant = dossierRepository.findById(patientId);
        DossierMedical dossier = existant.orElseGet(() -> new DossierMedical(patientId));

        dossier.setGroupeSanguin(request.groupeSanguin());
        dossier.setAllergies(request.allergies());
        dossier.setAntecedents(request.antecedents());
        dossier.setTraitements(request.traitements());

        boolean cree = existant.isEmpty();
        if (cree) {
            dossier = dossierRepository.save(dossier);
        }
        // Dossier existant : pas besoin de save(), JPA enregistre les changements en fin de transaction.
        return new Resultat(DossierMedicalResponse.from(dossier), cree);
    }

    public void delete(Long patientId) {
        verifierPatient(patientId);
        if (!dossierRepository.existsById(patientId)) {
            throw new ResourceNotFoundException("Aucun dossier médical pour le patient " + patientId);
        }
        dossierRepository.deleteById(patientId);
    }

    private void verifierPatient(Long patientId) {
        if (!patientRepository.existsById(patientId)) {
            throw new ResourceNotFoundException("Aucun patient avec l'id " + patientId);
        }
    }
}
