package com.najda.hospital_service.service;

import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.BedAvailabilityRepository;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import com.najda.hospital_service.repository.EquipmentRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de la suppression d'un hôpital : les repositories sont simulés avec Mockito
 * (aucune base de données, aucun contexte Spring).
 */
@ExtendWith(MockitoExtension.class)
class HospitalServiceTest {

    @Mock
    private HospitalRepository hospitalRepository;

    @Mock
    private BedAvailabilityRepository bedAvailabilityRepository;

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private EmergencyArrivalRepository emergencyArrivalRepository;

    @InjectMocks
    private HospitalService hospitalService;

    @Test
    @DisplayName("delete supprime les lits, puis les équipements, puis les arrivées, puis l'hôpital")
    void delete_ordreDesSuppressions() {
        when(hospitalRepository.existsById(5L)).thenReturn(true);

        hospitalService.delete(5L);

        // Vérifie l'ordre exact des appels (sinon les clés étrangères bloqueraient la suppression)
        InOrder ordre = inOrder(bedAvailabilityRepository, equipmentRepository,
                emergencyArrivalRepository, hospitalRepository);
        ordre.verify(bedAvailabilityRepository).deleteByHospitalId(5L);
        ordre.verify(equipmentRepository).deleteByHospitalId(5L);
        ordre.verify(emergencyArrivalRepository).deleteByHospitalId(5L);
        ordre.verify(hospitalRepository).deleteById(5L);
    }

    @Test
    @DisplayName("delete renvoie 404 si l'hôpital n'existe pas, sans rien supprimer")
    void delete_hopitalInconnu_404() {
        when(hospitalRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> hospitalService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
        verify(bedAvailabilityRepository, never()).deleteByHospitalId(anyLong());
        verify(equipmentRepository, never()).deleteByHospitalId(anyLong());
        verify(emergencyArrivalRepository, never()).deleteByHospitalId(anyLong());
        verify(hospitalRepository, never()).deleteById(anyLong());
    }
}
