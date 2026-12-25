package com.najda.patient.service;

import com.najda.patient.dto.ContactUrgenceRequest;
import com.najda.patient.dto.ContactUrgenceResponse;
import com.najda.patient.entity.ContactUrgence;
import com.najda.patient.entity.Patient;
import com.najda.patient.exception.ResourceNotFoundException;
import com.najda.patient.repository.ContactUrgenceRepository;
import com.najda.patient.repository.PatientRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class ContactUrgenceService {

    private final ContactUrgenceRepository contactRepository;
    private final PatientRepository patientRepository;

    public ContactUrgenceService(ContactUrgenceRepository contactRepository,
                                 PatientRepository patientRepository) {
        this.contactRepository = contactRepository;
        this.patientRepository = patientRepository;
    }

    @Transactional(readOnly = true)
    public List<ContactUrgenceResponse> findAll(Long patientId) {
        verifierPatient(patientId);
        return contactRepository.findByPatientIdOrderByIdAsc(patientId).stream()
                .map(ContactUrgenceResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public ContactUrgenceResponse findOne(Long patientId, Long contactId) {
        return ContactUrgenceResponse.from(getContactOrThrow(patientId, contactId));
    }

    public ContactUrgenceResponse create(Long patientId, ContactUrgenceRequest request) {
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun patient avec l'id " + patientId));
        ContactUrgence contact = new ContactUrgence(patient, request.nom(), request.telephone(), request.lien());
        return ContactUrgenceResponse.from(contactRepository.save(contact));
    }

    public ContactUrgenceResponse update(Long patientId, Long contactId, ContactUrgenceRequest request) {
        ContactUrgence contact = getContactOrThrow(patientId, contactId);
        contact.setNom(request.nom());
        contact.setTelephone(request.telephone());
        contact.setLien(request.lien());
        // Entité suivie par JPA : l'UPDATE part à la fin de la transaction.
        return ContactUrgenceResponse.from(contact);
    }

    public void delete(Long patientId, Long contactId) {
        contactRepository.delete(getContactOrThrow(patientId, contactId));
    }

    private ContactUrgence getContactOrThrow(Long patientId, Long contactId) {
        verifierPatient(patientId);
        return contactRepository.findByIdAndPatientId(contactId, patientId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun contact d'urgence " + contactId + " pour le patient " + patientId));
    }

    private void verifierPatient(Long patientId) {
        if (!patientRepository.existsById(patientId)) {
            throw new ResourceNotFoundException("Aucun patient avec l'id " + patientId);
        }
    }
}
