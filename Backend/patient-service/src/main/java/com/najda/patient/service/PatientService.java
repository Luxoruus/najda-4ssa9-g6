package com.najda.patient.service;

import com.najda.patient.dto.PatientCreateRequest;
import com.najda.patient.dto.PatientResponse;
import com.najda.patient.dto.PatientUpdateRequest;
import com.najda.patient.entity.Patient;
import com.najda.patient.entity.Role;
import com.najda.patient.entity.User;
import com.najda.patient.exception.BadRequestException;
import com.najda.patient.exception.ConflictException;
import com.najda.patient.exception.ResourceNotFoundException;
import com.najda.patient.repository.ContactUrgenceRepository;
import com.najda.patient.repository.DossierMedicalRepository;
import com.najda.patient.repository.PatientRepository;
import com.najda.patient.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional   // chaque méthode publique s'exécute dans une transaction
public class PatientService {

    private final PatientRepository patientRepository;
    private final UserRepository userRepository;
    private final DossierMedicalRepository dossierMedicalRepository;
    private final ContactUrgenceRepository contactUrgenceRepository;

    // Injection par constructeur : Spring fournit les repositories automatiquement.
    public PatientService(PatientRepository patientRepository, UserRepository userRepository,
                          DossierMedicalRepository dossierMedicalRepository,
                          ContactUrgenceRepository contactUrgenceRepository) {
        this.patientRepository = patientRepository;
        this.userRepository = userRepository;
        this.dossierMedicalRepository = dossierMedicalRepository;
        this.contactUrgenceRepository = contactUrgenceRepository;
    }

    public PatientResponse create(PatientCreateRequest request) {
        verifierComptePatient(request.id());
        // Indispensable avec un id fourni : sans ce test, save() mettrait à jour
        // la fiche existante au lieu de refuser la création.
        if (patientRepository.existsById(request.id())) {
            throw new ConflictException("Un patient avec l'id " + request.id() + " existe déjà");
        }
        Patient patient = new Patient(
                request.id(),
                request.nom(),
                request.prenom(),
                request.dateNaissance(),
                request.telephone(),
                request.adresse()
        );
        return PatientResponse.from(patientRepository.save(patient));
    }

    @Transactional(readOnly = true)
    public List<PatientResponse> findAll() {
        return patientRepository.findAll().stream()
                .map(PatientResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public PatientResponse findById(Long id) {
        return PatientResponse.from(getPatientOrThrow(id));
    }

    public PatientResponse update(Long id, PatientUpdateRequest request) {
        Patient patient = getPatientOrThrow(id);
        patient.setNom(request.nom());
        patient.setPrenom(request.prenom());
        patient.setDateNaissance(request.dateNaissance());
        patient.setTelephone(request.telephone());
        patient.setAdresse(request.adresse());
        // Pas besoin d'appeler save() : l'entité chargée est suivie par JPA,
        // l'UPDATE part automatiquement à la fin de la transaction.
        return PatientResponse.from(patient);
    }

    public void delete(Long id) {
        // deleteById ne signale rien si l'id n'existe pas : on vérifie avant pour renvoyer 404.
        if (!patientRepository.existsById(id)) {
            throw new ResourceNotFoundException("Aucun patient avec l'id " + id);
        }
        // Les contacts d'urgence et le dossier médical appartiennent à la fiche : on les supprime avec elle.
        contactUrgenceRepository.deleteByPatientId(id);
        if (dossierMedicalRepository.existsById(id)) {
            dossierMedicalRepository.deleteById(id);
        }
        patientRepository.deleteById(id);
    }

    @Transactional(readOnly = true)
    public List<PatientResponse> search(String q) {
        if (q == null || q.isBlank()) {
            throw new BadRequestException("Le paramètre q ne doit pas être vide");
        }
        String terme = q.trim();
        return patientRepository
                .findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(terme, terme)
                .stream()
                .map(PatientResponse::from)
                .toList();
    }

    // Patient.id = User.id : le compte doit exister et avoir le rôle PATIENT.
    private void verifierComptePatient(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BadRequestException("Aucun compte utilisateur avec l'id " + userId));
        if (user.getRole() != Role.PATIENT) {
            throw new BadRequestException("Le compte " + userId + " a le rôle " + user.getRole()
                    + " : seul un compte PATIENT peut avoir une fiche patient");
        }
    }

    private Patient getPatientOrThrow(Long id) {
        return patientRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun patient avec l'id " + id));
    }
}
