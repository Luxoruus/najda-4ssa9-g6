package com.najda.hospital_service.controller;

import com.najda.hospital_service.dto.BedAvailabilityResponse;
import com.najda.hospital_service.dto.BedUpdateRequest;
import com.najda.hospital_service.exception.ErrorResponse;
import com.najda.hospital_service.service.BedAvailabilityService;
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
 * Points d'entrée REST de la disponibilité des lits d'un hôpital.
 * Les erreurs (400, 404, 409, 503) sont gérées par le GlobalExceptionHandler.
 */
@RestController
@RequestMapping("/api/hospitals/{id}/beds")
@RequiredArgsConstructor
public class BedAvailabilityController {

    private final BedAvailabilityService bedAvailabilityService;

    // GET /api/hospitals/{id}/beds -> 200 ou 404
    @Operation(
            summary = "Lits par spécialité d'un hôpital",
            description = "Renvoie, pour chaque spécialité, le nombre total de lits et le nombre de lits disponibles."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Liste des lits (vide si aucun lit enregistré)"),
            @ApiResponse(responseCode = "404", description = "Hôpital introuvable",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping
    public ResponseEntity<List<BedAvailabilityResponse>> findByHospital(
            @Parameter(description = "Identifiant de l'hôpital", example = "1")
            @PathVariable Long id) {
        return ResponseEntity.ok(bedAvailabilityService.findByHospital(id));
    }

    // PATCH /api/hospitals/{id}/beds -> 200, 400, 404 ou 409
    @Operation(
            summary = "Mettre à jour les lits d'une spécialité",
            description = "Met à jour le nombre de lits disponibles (et éventuellement le total) pour une spécialité. "
                    + "Si l'hôpital n'a pas encore de lits pour cette spécialité, la ligne est créée : "
                    + "totalBeds est alors obligatoire."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Ligne de lits mise à jour ou créée"),
            @ApiResponse(responseCode = "400",
                    description = "Champ manquant, valeur négative, ou totalBeds absent pour une nouvelle ligne",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Hôpital ou spécialité introuvable",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "409", description = "availableBeds dépasse totalBeds",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PatchMapping
    public ResponseEntity<BedAvailabilityResponse> updateBeds(
            @Parameter(description = "Identifiant de l'hôpital", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody BedUpdateRequest request) {
        return ResponseEntity.ok(bedAvailabilityService.updateBeds(id, request));
    }
}
