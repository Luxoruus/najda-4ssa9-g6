package com.najda.hospital_service.service;

import com.najda.hospital_service.dto.EquipmentResponse;
import com.najda.hospital_service.dto.EquipmentStatusRequest;
import com.najda.hospital_service.entity.Equipment;
import com.najda.hospital_service.entity.EquipmentStatus;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.exception.BadRequestException;
import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.EquipmentRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de EquipmentService : les repositories sont simulés avec Mockito
 * (aucune base de données, aucun contexte Spring).
 */
@ExtendWith(MockitoExtension.class)
class EquipmentServiceTest {

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private HospitalRepository hospitalRepository;

    @InjectMocks
    private EquipmentService equipmentService;

    private final Hospital hospital =
            new Hospital(1L, "CHU Charles Nicolle", "Tunis", "000", 36.7986, 10.1583, true);

    @Test
    @DisplayName("GET : 404 si l'hôpital n'existe pas")
    void findByHospital_hopitalInconnu_404() {
        when(hospitalRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> equipmentService.findByHospital(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("PATCH : 404 si l'hôpital n'existe pas")
    void updateStatus_hopitalInconnu_404() {
        when(hospitalRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> equipmentService.updateStatus(99L, 1L, new EquipmentStatusRequest("IN_USE")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Hôpital");
        verify(equipmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("PATCH : 404 si l'équipement appartient à un autre hôpital")
    void updateStatus_equipementDUnAutreHopital_404() {
        when(hospitalRepository.existsById(1L)).thenReturn(true);
        // L'équipement 4 existe, mais pas pour l'hôpital 1 : la recherche filtrée ne le trouve pas
        when(equipmentRepository.findByIdAndHospitalId(4L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> equipmentService.updateStatus(1L, 4L, new EquipmentStatusRequest("AVAILABLE")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Équipement");
        verify(equipmentRepository, never()).save(any());
    }

    @Test
    @DisplayName("PATCH : 400 si le statut est inconnu, avec la liste des valeurs autorisées")
    void updateStatus_statutInconnu_400() {
        assertThatThrownBy(() -> equipmentService.updateStatus(1L, 1L, new EquipmentStatusRequest("BROKEN")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("BROKEN")
                .hasMessageContaining("AVAILABLE")
                .hasMessageContaining("IN_USE")
                .hasMessageContaining("OUT_OF_SERVICE");
        // Le statut est vérifié avant tout accès aux données
        verifyNoInteractions(hospitalRepository, equipmentRepository);
    }

    @Test
    @DisplayName("PATCH : mise à jour du statut (minuscules acceptées) et de updatedAt")
    void updateStatus_ok() {
        LocalDateTime ancienneDate = LocalDateTime.now().minusDays(1);
        Equipment equipment = new Equipment(1L, hospital, "DEFIBRILLATOR", "Défibrillateur",
                EquipmentStatus.AVAILABLE, ancienneDate);
        when(hospitalRepository.existsById(1L)).thenReturn(true);
        when(equipmentRepository.findByIdAndHospitalId(1L, 1L)).thenReturn(Optional.of(equipment));
        when(equipmentRepository.save(any(Equipment.class))).thenAnswer(inv -> inv.getArgument(0));

        EquipmentResponse response = equipmentService.updateStatus(1L, 1L, new EquipmentStatusRequest("in_use"));

        assertThat(response.status()).isEqualTo(EquipmentStatus.IN_USE);
        assertThat(response.hospitalId()).isEqualTo(1L);
        assertThat(response.updatedAt()).isAfter(ancienneDate);
        verify(equipmentRepository).save(equipment);
    }
}
