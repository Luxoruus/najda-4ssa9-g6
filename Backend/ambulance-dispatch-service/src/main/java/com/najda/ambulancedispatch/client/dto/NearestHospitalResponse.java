package com.najda.ambulancedispatch.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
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
