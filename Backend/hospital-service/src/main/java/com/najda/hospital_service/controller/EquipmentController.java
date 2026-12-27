package com.najda.hospital_service.controller;

import com.najda.hospital_service.dto.EquipmentResponse;
import com.najda.hospital_service.dto.EquipmentStatusRequest;
import com.najda.hospital_service.exception.ErrorResponse;
import com.najda.hospital_service.service.EquipmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Points d'entrée REST des équipements d'un hôpital.
 * Les erreurs (400, 404, 503) sont gérées par le GlobalExceptionHandler.
 */
@RestController
@RequestMapping("/api/hospitals/{id}/equipment")
@RequiredArgsConstructor
public class EquipmentController {

    private final EquipmentService equipmentService;

    // GET /api/hospitals/{id}/equipment -> 200 ou 404
    @Operation(
            summary = "Équipements d'un hôpital",
            description = "Renvoie la liste des équipements de l'hôpital avec leur état."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des équipements (vide si aucun)"),
            @ApiResponse(responseCode = "404", description = "Hôpital introuvable",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<List<EquipmentResponse>> findByHospital(
            @Parameter(description = "Identifiant de l'hôpital", example = "1")
            @PathVariable Long id) {
        return ResponseEntity.ok(equipmentService.findByHospital(id));
    }

    // PATCH /api/hospitals/{id}/equipment/{equipmentId} -> 200, 400 ou 404
    @Operation(
            summary = "Changer l'état d'un équipement",
            description = "Met à jour l'état d'un équipement de l'hôpital : AVAILABLE, IN_USE ou OUT_OF_SERVICE."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Équipement mis à jour"),
            @ApiResponse(responseCode = "400", description = "Statut manquant ou inconnu",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404",
                    description = "Hôpital introuvable, ou équipement introuvable dans cet hôpital",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping("/{equipmentId}")
    public ResponseEntity<EquipmentResponse> updateStatus(
            @Parameter(description = "Identifiant de l'hôpital", example = "1")
            @PathVariable Long id,
            @Parameter(description = "Identifiant de l'équipement", example = "1")
            @PathVariable Long equipmentId,
            @Valid @RequestBody EquipmentStatusRequest request) {
        return ResponseEntity.ok(equipmentService.updateStatus(id, equipmentId, request));
    }
}
