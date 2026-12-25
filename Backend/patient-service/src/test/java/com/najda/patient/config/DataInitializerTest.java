package com.najda.patient.config;

import com.najda.patient.entity.ContactUrgence;
import com.najda.patient.entity.DossierMedical;
import com.najda.patient.entity.Patient;
import com.najda.patient.repository.ContactUrgenceRepository;
import com.najda.patient.repository.DossierMedicalRepository;
import com.najda.patient.repository.PatientRepository;
import com.najda.patient.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DataInitializerTest {

    @Mock private UserRepository userRepository;
    @Mock private PatientRepository patientRepository;
    @Mock private DossierMedicalRepository dossierMedicalRepository;
    @Mock private ContactUrgenceRepository contactUrgenceRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JdbcTemplate jdbcTemplate;

    @InjectMocks
    private DataInitializer dataInitializer;

    @Test
    void run_creeLesPatients1a3AttendusParLesAutresServices() {
        when(userRepository.count()).thenReturn(0L);
        when(patientRepository.count()).thenReturn(0L);
        when(passwordEncoder.encode("najda2026")).thenReturn("hash");
        when(patientRepository.save(any(Patient.class))).thenAnswer(invocation -> invocation.getArgument(0));

        dataInitializer.run();

        // comptes 1 à 3 insérés avec leur id, mot de passe chiffré
        verify(jdbcTemplate).update(anyString(), eq(1L), eq("mongi.sghari@najda.test"), eq("hash"), eq("PATIENT"));
        verify(jdbcTemplate).update(anyString(), eq(2L), eq("fatma.belhaj@najda.test"), eq("hash"), eq("PATIENT"));
        verify(jdbcTemplate).update(anyString(), eq(3L), eq("habib.trabelsi@najda.test"), eq("hash"), eq("PATIENT"));

        ArgumentCaptor<Patient> patients = ArgumentCaptor.forClass(Patient.class);
        verify(patientRepository, times(3)).save(patients.capture());
        assertEquals(List.of(1L, 2L, 3L), patients.getAllValues().stream().map(Patient::getId).toList());
        assertEquals("Trabelsi", patients.getAllValues().get(2).getNom());

        ArgumentCaptor<DossierMedical> dossiers = ArgumentCaptor.forClass(DossierMedical.class);
        verify(dossierMedicalRepository, times(3)).save(dossiers.capture());
        assertEquals(List.of("O+", "A+", "B-"),
                dossiers.getAllValues().stream().map(DossierMedical::getGroupeSanguin).toList());

        ArgumentCaptor<ContactUrgence> contacts = ArgumentCaptor.forClass(ContactUrgence.class);
        verify(contactUrgenceRepository, times(3)).save(contacts.capture());
        assertEquals(List.of(1L, 2L, 3L),
                contacts.getAllValues().stream().map(contact -> contact.getPatient().getId()).toList());
    }

    @Test
    void run_neTouchePasUneBaseQuiContientDejaDesDonnees() {
        when(userRepository.count()).thenReturn(4L);

        dataInitializer.run();

        verify(patientRepository, never()).save(any());
        verify(jdbcTemplate, never()).update(anyString(), any(Object[].class));
    }
}
