package com.najda.hospital_service.dto;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Corps de PATCH /api/hospitals/{id}/beds.
 * Les annotations de validation déclenchent une erreur 400 si elles ne sont pas respectées.
 * Les nombres sont des Integer (et non int) pour pouvoir détecter une valeur absente.
 */
public record BedUpdateRequest(

        @NotBlank(message = "Le code de spécialité est obligatoire")
        String specialtyCode,

        @NotNull(message = "Le nombre de lits disponibles est obligatoire")
        @Min(value = 0, message = "Le nombre de lits disponibles ne peut pas être négatif")
        Integer availableBeds,

        // Facultatif pour une ligne existante, obligatoire pour créer une nouvelle ligne
        @Min(value = 0, message = "Le nombre total de lits ne peut pas être négatif")
        Integer totalBeds
) {
}
