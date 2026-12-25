package com.najda.patient.service;

import com.najda.patient.dto.ContactUrgenceRequest;
import com.najda.patient.dto.ContactUrgenceResponse;
import com.najda.patient.entity.ContactUrgence;
import com.najda.patient.entity.Patient;
import com.najda.patient.exception.ResourceNotFoundException;
import com.najda.patient.repository.ContactUrgenceRepository;
import com.najda.patient.repository.PatientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ContactUrgenceServiceTest {

    @Mock
    private ContactUrgenceRepository contactRepository;
    @Mock
    private PatientRepository patientRepository;

    @InjectMocks
    private ContactUrgenceService contactUrgenceService;

    private final Patient patient = new Patient(3L, "Belhaj", "Fatma", LocalDate.of(1947, 9, 5),
            "+21697333444", "Rue Ibn Khaldoun, El Mourouj");
    private final ContactUrgenceRequest request = new ContactUrgenceRequest("Sami Belhaj", "+21622987654", "Fils");

    @Test
    void create_ajouteUnContactAuPatient() {
        when(patientRepository.findById(3L)).thenReturn(Optional.of(patient));
        when(contactRepository.save(any(ContactUrgence.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ContactUrgenceResponse response = contactUrgenceService.create(3L, request);

        assertEquals(3L, response.patientId());
        assertEquals("Sami Belhaj", response.nom());
        assertEquals("Fils", response.lien());
    }

    @Test
    void create_renvoie404SiLePatientNexistePas() {
        when(patientRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> contactUrgenceService.create(99L, request));
        verify(contactRepository, never()).save(any());
    }

    @Test
    void findOne_renvoie404PourLeContactDunAutrePatient() {
        when(patientRepository.existsById(3L)).thenReturn(true);
        when(contactRepository.findByIdAndPatientId(10L, 3L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> contactUrgenceService.findOne(3L, 10L));
    }

    @Test
    void update_modifieLeContact() {
        ContactUrgence contact = new ContactUrgence(patient, "Ancien nom", "+21600000000", "Voisin");
        when(patientRepository.existsById(3L)).thenReturn(true);
        when(contactRepository.findByIdAndPatientId(10L, 3L)).thenReturn(Optional.of(contact));

        ContactUrgenceResponse response = contactUrgenceService.update(3L, 10L, request);

        assertEquals("Sami Belhaj", response.nom());
        assertEquals("+21622987654", contact.getTelephone());
    }

    @Test
    void delete_supprimeLeContact() {
        ContactUrgence contact = new ContactUrgence(patient, "Sami Belhaj", "+21622987654", "Fils");
        when(patientRepository.existsById(3L)).thenReturn(true);
        when(contactRepository.findByIdAndPatientId(10L, 3L)).thenReturn(Optional.of(contact));

        contactUrgenceService.delete(3L, 10L);

        verify(contactRepository).delete(contact);
    }
}
