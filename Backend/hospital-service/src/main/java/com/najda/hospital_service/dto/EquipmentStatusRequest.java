package com.najda.hospital_service.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;

/**
 * Corps de PATCH /api/hospitals/{id}/equipment/{equipmentId}.
 * status est reçu en texte (et non directement en enum) pour pouvoir renvoyer
 * un message clair en français si la valeur est inconnue.
 */
public record EquipmentStatusRequest(

        @Schema(description = "Nouvel état de l'équipement",
                allowableValues = {"AVAILABLE", "IN_USE", "OUT_OF_SERVICE"}, example = "IN_USE")
        @NotBlank(message = "Le statut est obligatoire")
        String status
) {
}
