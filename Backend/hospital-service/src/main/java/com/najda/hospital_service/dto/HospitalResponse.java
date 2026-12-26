package com.najda.hospital_service.dto;

import com.najda.hospital_service.entity.Hospital;

/**
 * Données renvoyées au client. On n'expose jamais directement l'entité JPA.
 */
public record HospitalResponse(
        Long id,
        String name,
        String address,
        String phone,
        double latitude,
        double longitude,
        boolean emergencyService
) {

    // Conversion entité -> DTO de réponse
    public static HospitalResponse fromEntity(Hospital hospital) {
        return new HospitalResponse(
                hospital.getId(),
                hospital.getName(),
                hospital.getAddress(),
                hospital.getPhone(),
                hospital.getLatitude(),
                hospital.getLongitude(),
                hospital.isEmergencyService()
        );
    }
}
