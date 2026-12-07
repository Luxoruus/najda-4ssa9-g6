package com.najda.ambulancedispatch.client.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MedicalRecordExternalDto(
        Long id,
        @JsonAlias("bloodType") String groupeSanguin,
        String allergies,
        @JsonAlias("medicalNotes") String antecedents,
        @JsonAlias("treatments") String traitements
) {
}
