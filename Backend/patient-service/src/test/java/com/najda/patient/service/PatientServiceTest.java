package com.najda.patient.service;

import com.najda.patient.dto.PatientCreateRequest;
import com.najda.patient.dto.PatientResponse;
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

// Tests unitaires : les repositories sont simulés avec Mockito, aucune base de données n'est nécessaire.
@ExtendWith(MockitoExtension.class)
class PatientServiceTest {

    @Mock
    private PatientRepository patientRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private DossierMedicalRepository dossierMedicalRepository;
    @Mock
    private ContactUrgenceRepository contactUrgenceRepository;

    @InjectMocks
    private PatientService patientService;

    private final PatientCreateRequest request = new PatientCreateRequest(
            7L, "Sghari", "Mongi", LocalDate.of(1944, 3, 12), "+21698111222", "22 Avenue Jugurtha, Tunis");

    @Test
    void create_enregistreLaFichePourUnComptePatient() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(compte(Role.PATIENT)));
        when(patientRepository.existsById(7L)).thenReturn(false);
        when(patientRepository.save(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        PatientResponse response = patientService.create(request);

        assertEquals(7L, response.id());
        assertEquals("Sghari", response.nom());
        verify(patientRepository).save(any(Patient.class));
    }

    @Test
    void create_refuseUnIdDejaUtilise() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(compte(Role.PATIENT)));
        when(patientRepository.existsById(7L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> patientService.create(request));
        verify(patientRepository, never()).save(any());
    }

    @Test
    void create_refuseSansCompteUtilisateur() {
        when(userRepository.findById(7L)).thenReturn(Optional.empty());

        assertThrows(BadRequestException.class, () -> patientService.create(request));
    }

    @Test
    void create_refuseUnCompteQuiNestPasPatient() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(compte(Role.AMBULANCIER)));

        assertThrows(BadRequestException.class, () -> patientService.create(request));
    }

    @Test
    void delete_supprimeContactsDossierEtFiche() {
        when(patientRepository.existsById(7L)).thenReturn(true);
        when(dossierMedicalRepository.existsById(7L)).thenReturn(true);

        patientService.delete(7L);

        verify(contactUrgenceRepository).deleteByPatientId(7L);
        verify(dossierMedicalRepository).deleteById(7L);
        verify(patientRepository).deleteById(7L);
    }

    @Test
    void delete_renvoie404SiLaFicheNexistePas() {
        when(patientRepository.existsById(99L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> patientService.delete(99L));
        verify(patientRepository, never()).deleteById(any());
    }

    @Test
    void search_refuseUnTexteVide() {
        assertThrows(BadRequestException.class, () -> patientService.search("  "));
    }

    private User compte(Role role) {
        return new User("compte@najda.test", "hash", role);
    }
}
