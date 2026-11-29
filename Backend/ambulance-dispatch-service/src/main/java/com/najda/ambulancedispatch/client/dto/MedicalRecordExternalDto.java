package com.najda.ambulancedispatch.client.dto;

public record MedicalRecordExternalDto(
        Long id,
        String groupeSanguin,
        String allergies,
        String antecedents,
        String traitements
) {
}
