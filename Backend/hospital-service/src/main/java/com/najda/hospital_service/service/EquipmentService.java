package com.najda.hospital_service.service;

import com.najda.hospital_service.dto.EquipmentResponse;
import com.najda.hospital_service.dto.EquipmentStatusRequest;
import com.najda.hospital_service.entity.Equipment;
import com.najda.hospital_service.entity.EquipmentStatus;
import com.najda.hospital_service.exception.BadRequestException;
import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.EquipmentRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Logique métier des équipements d'un hôpital.
 */
@Service
@RequiredArgsConstructor // injection des repositories par le constructeur
public class EquipmentService {

    private final EquipmentRepository equipmentRepository;
    private final HospitalRepository hospitalRepository;

    // Équipements d'un hôpital (404 si l'hôpital n'existe pas, liste vide s'il n'en a aucun)
    @Transactional(readOnly = true)
    public List<EquipmentResponse> findByHospital(Long hospitalId) {
        checkHospitalExists(hospitalId);
        return equipmentRepository.findByHospitalIdOrderByTypeAscIdAsc(hospitalId)
                .stream()
                .map(EquipmentResponse::fromEntity)
                .toList();
    }

    // Changement d'état d'un équipement
    @Transactional
    public EquipmentResponse updateStatus(Long hospitalId, Long equipmentId, EquipmentStatusRequest request) {
        // 400 si le statut est inconnu (vérifié avant de chercher en base)
        EquipmentStatus status = parseStatus(request.status());

        // 404 si l'hôpital n'existe pas
        checkHospitalExists(hospitalId);

        // 404 si l'équipement n'existe pas ou appartient à un autre hôpital
        Equipment equipment = equipmentRepository.findByIdAndHospitalId(equipmentId, hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Équipement introuvable avec l'id " + equipmentId + " pour l'hôpital " + hospitalId));

        equipment.setStatus(status);
        equipment.setUpdatedAt(LocalDateTime.now());
        return EquipmentResponse.fromEntity(equipmentRepository.save(equipment));
    }

    // --- Méthodes utilitaires ---

    private void checkHospitalExists(Long hospitalId) {
        if (!hospitalRepository.existsById(hospitalId)) {
            throw new ResourceNotFoundException("Hôpital introuvable avec l'id " + hospitalId);
        }
    }

    // Convertit le texte reçu en EquipmentStatus ("in_use" est accepté comme "IN_USE").
    // 400 avec la liste des valeurs autorisées si la valeur est inconnue.
    private EquipmentStatus parseStatus(String value) {
        try {
            return EquipmentStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Statut inconnu : '" + value + "'. Valeurs autorisées : "
                    + Arrays.toString(EquipmentStatus.values()));
        }
    }
}
