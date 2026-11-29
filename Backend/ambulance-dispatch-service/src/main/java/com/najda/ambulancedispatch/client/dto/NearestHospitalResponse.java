package com.najda.ambulancedispatch.client.dto;

public record NearestHospitalResponse(
        Long id,
        String name,
        String address,
        String phone,
        Double latitude,
        Double longitude,
        boolean emergencyService
) {
}
