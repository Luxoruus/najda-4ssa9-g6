package com.najda.hospital_service.dto;

import com.najda.hospital_service.entity.Hospital;

/**
 * Réponse de GET /api/hospitals/nearest : l'hôpital le plus proche et sa distance en km.
 */
public record NearestHospitalResponse(
        Long id,
        String name,
        String address,
        String phone,
        double latitude,
        double longitude,
        boolean emergencyService,
        double distanceKm
) {

    // Conversion entité + distance calculée -> DTO de réponse
    public static NearestHospitalResponse fromEntity(Hospital hospital, double distanceKm) {
        return new NearestHospitalResponse(
                hospital.getId(),
                hospital.getName(),
                hospital.getAddress(),
                hospital.getPhone(),
                hospital.getLatitude(),
                hospital.getLongitude(),
                hospital.isEmergencyService(),
                distanceKm
        );
    }
}
