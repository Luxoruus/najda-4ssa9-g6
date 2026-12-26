package com.najda.hospital_service.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Données envoyées par le client pour créer (POST) ou modifier (PUT) un hôpital.
 * Les annotations de validation déclenchent une erreur 400 si elles ne sont pas respectées.
 * latitude et longitude sont des Double (et non double) pour pouvoir détecter une valeur absente.
 */
public record HospitalRequest(

        @NotBlank(message = "Le nom est obligatoire")
        String name,

        String address,

        String phone,

        @NotNull(message = "La latitude est obligatoire")
        @DecimalMin(value = "-90.0", message = "La latitude doit être comprise entre -90 et 90")
        @DecimalMax(value = "90.0", message = "La latitude doit être comprise entre -90 et 90")
        Double latitude,

        @NotNull(message = "La longitude est obligatoire")
        @DecimalMin(value = "-180.0", message = "La longitude doit être comprise entre -180 et 180")
        @DecimalMax(value = "180.0", message = "La longitude doit être comprise entre -180 et 180")
        Double longitude,

        // Si le champ est absent du JSON, il vaut false
        boolean emergencyService
) {
}
