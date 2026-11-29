package com.najda.ambulancedispatch.client.dto;

public record PatientExternalDto(
        Long id,
        String nom,
        String prenom,
        String telephone,
        String adresse,
        Double latitude,
        Double longitude
) {
}
