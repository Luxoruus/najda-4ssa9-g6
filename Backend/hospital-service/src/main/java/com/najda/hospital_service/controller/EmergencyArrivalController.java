package com.najda.hospital_service.controller;

import com.najda.hospital_service.dto.ArrivalStatusRequest;
import com.najda.hospital_service.dto.EmergencyArrivalResponse;
import com.najda.hospital_service.exception.ErrorResponse;
import com.najda.hospital_service.service.EmergencyArrivalService;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Points d'entrée REST du tableau des arrivées d'urgence d'un hôpital.
 * Les erreurs (400, 404, 503) sont gérées par le GlobalExceptionHandler.
 */
@RestController
@RequestMapping("/api/hospitals/{id}/arrivals")
@RequiredArgsConstructor
public class EmergencyArrivalController {

    private final EmergencyArrivalService emergencyArrivalService;

    // GET /api/hospitals/{id}/arrivals?status= -> 200, 400 ou 404
    @Operation(
            summary = "Tableau des arrivées d'urgence d'un hôpital",
            description = "Renvoie les arrivées attendues par l'hôpital, triées par temps d'arrivée estimé "
                    + "croissant (les arrivées sans ETA en dernier), puis par date de création. "
                    + "Filtre facultatif sur l'état."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des arrivées (vide si aucune)"),
            @ApiResponse(responseCode = "400", description = "Filtre status inconnu",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Hôpital introuvable",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<List<EmergencyArrivalResponse>> findByHospital(
            @Parameter(description = "Identifiant de l'hôpital", example = "1")
            @PathVariable Long id,
            @Parameter(description = "Filtre facultatif : ANNOUNCED, EN_ROUTE, ARRIVED ou CANCELLED",
                    example = "EN_ROUTE")
            @RequestParam(required = false) String status) {
        return ResponseEntity.ok(emergencyArrivalService.findByHospital(id, status));
    }

    // PATCH /api/hospitals/{id}/arrivals/{arrivalId}/status -> 200, 400 ou 404
    @Operation(
            summary = "Changer l'état d'une arrivée",
            description = "Met à jour l'état d'une arrivée de l'hôpital : ANNOUNCED, EN_ROUTE, ARRIVED ou "
                    + "CANCELLED (minuscules acceptées). Aucune règle de transition n'est imposée."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Arrivée mise à jour"),
            @ApiResponse(responseCode = "400", description = "Statut manquant ou inconnu",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404",
                    description = "Hôpital introuvable, ou arrivée introuvable pour cet hôpital",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping("/{arrivalId}/status")
    public ResponseEntity<EmergencyArrivalResponse> updateStatus(
            @Parameter(description = "Identifiant de l'hôpital", example = "1")
            @PathVariable Long id,
            @Parameter(description = "Identifiant de l'arrivée", example = "1")
            @PathVariable Long arrivalId,
            @Valid @RequestBody ArrivalStatusRequest request) {
        return ResponseEntity.ok(emergencyArrivalService.updateStatus(id, arrivalId, request));
    }
}
