package com.najda.hospital_service.dto;

import com.najda.hospital_service.entity.BedAvailability;

import java.time.LocalDateTime;

/**
 * Disponibilité des lits d'un hôpital pour une spécialité, renvoyée au client.
 */
public record BedAvailabilityResponse(
        Long id,
        Long hospitalId,
        String specialtyCode,
        String specialtyName,
        int totalBeds,
        int availableBeds,
        LocalDateTime updatedAt
) {

    // Conversion entité -> DTO de réponse
    public static BedAvailabilityResponse fromEntity(BedAvailability bed) {
        return new BedAvailabilityResponse(
                bed.getId(),
                bed.getHospital().getId(),
                bed.getSpecialty().getCode(),
                bed.getSpecialty().getName(),
                bed.getTotalBeds(),
                bed.getAvailableBeds(),
                bed.getUpdatedAt()
        );
    }
}
