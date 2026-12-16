package com.najda.hospital_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Corps de PATCH /api/hospitals/{id}/arrivals/{arrivalId}/status.
 * status est reçu en texte (et non directement en enum) pour pouvoir renvoyer
 * un message clair en français si la valeur est inconnue.
 */
public record ArrivalStatusRequest(

        @Schema(description = "Nouvel état de l'arrivée",
                allowableValues = {"ANNOUNCED", "EN_ROUTE", "ARRIVED", "CANCELLED"}, example = "ARRIVED")
        @NotBlank(message = "Le statut est obligatoire")
        String status
) {
}
