package com.najda.hospital_service.controller;

import com.najda.hospital_service.dto.MedicalRecordTransferRequest;
import com.najda.hospital_service.dto.MedicalRecordTransferResponse;
import com.najda.hospital_service.exception.ErrorResponse;
import com.najda.hospital_service.service.MedicalRecordTransferService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Point d'entrée REST de la réception des dossiers médicaux avant l'arrivée du patient.
 * Les erreurs (400, 404, 503) sont gérées par le GlobalExceptionHandler.
 * Le 401 et le 403 sont gérés par SecurityConfig, quand la sécurité est activée.
 */
@RestController
@RequestMapping("/api/hospitals/{id}/ehr")
@RequiredArgsConstructor
public class MedicalRecordTransferController {

    private final MedicalRecordTransferService medicalRecordTransferService;

    // POST /api/hospitals/{id}/ehr -> 201, 400 ou 404
    @Operation(
            summary = "Recevoir la transmission d'un dossier médical",
            description = "Enregistre la transmission d'un dossier médical à l'hôpital avant l'arrivée du patient. "
                    + "Seule une référence au dossier est transmise, pas son contenu. "
                    + "Chaque appel crée une nouvelle transmission."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Transmission enregistrée"),
            @ApiResponse(responseCode = "400", description = "Champ manquant ou invalide",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404", description = "Hôpital introuvable",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @PostMapping
    public ResponseEntity<MedicalRecordTransferResponse> receive(
            @Parameter(description = "Identifiant de l'hôpital", example = "1")
            @PathVariable Long id,
            @Valid @RequestBody MedicalRecordTransferRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(medicalRecordTransferService.receive(id, request));
    }
}
