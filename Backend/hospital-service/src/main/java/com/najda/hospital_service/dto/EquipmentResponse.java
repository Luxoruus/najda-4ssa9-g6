package com.najda.hospital_service.dto;

import com.najda.hospital_service.entity.Equipment;
import com.najda.hospital_service.entity.EquipmentStatus;

import java.time.LocalDateTime;

/**
 * Équipement d'un hôpital, renvoyé au client.
 */
public record EquipmentResponse(
        Long id,
        Long hospitalId,
        String type,
        String name,
        EquipmentStatus status,
        LocalDateTime updatedAt
) {

    // Conversion entité -> DTO de réponse
    public static EquipmentResponse fromEntity(Equipment equipment) {
        return new EquipmentResponse(
                equipment.getId(),
                equipment.getHospital().getId(),
                equipment.getType(),
                equipment.getName(),
                equipment.getStatus(),
                equipment.getUpdatedAt()
        );
    }
}
