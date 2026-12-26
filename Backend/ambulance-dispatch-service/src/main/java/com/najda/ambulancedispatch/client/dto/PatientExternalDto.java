package com.najda.ambulancedispatch.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record PatientExternalDto(
        Long id,
        @JsonAlias("lastName") String nom,
        @JsonAlias("firstName") String prenom,
        @JsonAlias("phone") String telephone,
        @JsonAlias("address") String adresse,
        Double latitude,
        Double longitude
) {
}
