package com.najda.patient.service;

import com.najda.patient.dto.DossierMedicalRequest;
import com.najda.patient.entity.DossierMedical;
import com.najda.patient.exception.ResourceNotFoundException;
import com.najda.patient.repository.DossierMedicalRepository;
import com.najda.patient.repository.PatientRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DossierMedicalServiceTest {

    @Mock
    private DossierMedicalRepository dossierRepository;
    @Mock
    private PatientRepository patientRepository;

    @InjectMocks
    private DossierMedicalService dossierMedicalService;

    private final DossierMedicalRequest request =
            new DossierMedicalRequest("O+", "Pénicilline", "Hypertension", "Amlodipine 5 mg");

    @Test
    void findByPatientId_renvoie404SiLePatientNexistePas() {
        when(patientRepository.existsById(5L)).thenReturn(false);

        assertThrows(ResourceNotFoundException.class, () -> dossierMedicalService.findByPatientId(5L));
    }

    @Test
    void findByPatientId_renvoie404SiLeDossierNexistePas() {
        when(patientRepository.existsById(5L)).thenReturn(true);
        when(dossierRepository.findById(5L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> dossierMedicalService.findByPatientId(5L));
    }

    @Test
    void createOrUpdate_creeLeDossierSilNexistePas() {
        when(patientRepository.existsById(5L)).thenReturn(true);
        when(dossierRepository.findById(5L)).thenReturn(Optional.empty());
        when(dossierRepository.save(any(DossierMedical.class))).thenAnswer(invocation -> invocation.getArgument(0));

        DossierMedicalService.Resultat resultat = dossierMedicalService.createOrUpdate(5L, request);

        assertTrue(resultat.cree());
        // "id" (lu par Dispatch) et "patientId" (lu par Incident) valent l'id du patient
        assertEquals(5L, resultat.dossier().id());
        assertEquals(5L, resultat.dossier().patientId());
        assertEquals("O+", resultat.dossier().groupeSanguin());
    }

    @Test
    void createOrUpdate_modifieLeDossierExistant() {
        DossierMedical existant = new DossierMedical(5L);
        existant.setGroupeSanguin("A+");
        when(patientRepository.existsById(5L)).thenReturn(true);
        when(dossierRepository.findById(5L)).thenReturn(Optional.of(existant));

        DossierMedicalService.Resultat resultat = dossierMedicalService.createOrUpdate(5L, request);

        assertFalse(resultat.cree());
        assertEquals("O+", existant.getGroupeSanguin());
        verify(dossierRepository, never()).save(any());
    }
}
