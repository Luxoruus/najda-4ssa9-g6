package com.najda.hospital_service.controller;

import com.najda.hospital_service.dto.HospitalRequest;
import com.najda.hospital_service.dto.HospitalResponse;
import com.najda.hospital_service.dto.NearestHospitalResponse;
import com.najda.hospital_service.exception.ErrorResponse;
import com.najda.hospital_service.service.HospitalService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;

/**
 * Points d'entrée REST du CRUD des hôpitaux.
 * Les erreurs (400, 404, 503) sont gérées par le GlobalExceptionHandler.
 */
@RestController
@RequestMapping("/api/hospitals")
@RequiredArgsConstructor
public class HospitalController {

    private final HospitalService hospitalService;

    // GET /api/hospitals -> 200
    @GetMapping
    public ResponseEntity<List<HospitalResponse>> findAll() {
        return ResponseEntity.ok(hospitalService.findAll());
    }

    // GET /api/hospitals/nearest?lat=&lng=&specialty= -> 200, 400 ou 404
    // Pas de conflit avec /{id} : Spring choisit toujours le chemin littéral "/nearest"
    // avant le chemin à variable "/{id}" (le plus précis gagne).
    @Operation(
            summary = "Hôpital avec urgences le plus proche",
            description = "Renvoie l'hôpital disposant d'un service d'urgences le plus proche du point "
                    + "(lat, lng), avec la distance en km calculée par la formule de Haversine. "
                    + "Si specialty est fourni, seuls les hôpitaux avec urgences ET au moins un lit libre "
                    + "pour cette spécialité sont pris en compte (code insensible à la casse)."
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Hôpital le plus proche trouvé"),
            @ApiResponse(responseCode = "400", description = "lat ou lng manquant, non numérique ou hors limites",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class))),
            @ApiResponse(responseCode = "404",
                    description = "Aucun hôpital avec service d'urgences (et lits libres pour la spécialité "
                            + "demandée), ou code de spécialité inconnu",
                    content = @Content(schema = @Schema(implementation = ErrorResponse.class)))
    })
    @GetMapping("/nearest")
    public ResponseEntity<NearestHospitalResponse> findNearest(
            @Parameter(description = "Latitude du patient, entre -90 et 90", example = "36.8065", required = true)
            @RequestParam Double lat,
            @Parameter(description = "Longitude du patient, entre -180 et 180", example = "10.1815", required = true)
            @RequestParam Double lng,
            @Parameter(description = "Code de spécialité (facultatif, minuscules acceptées) : ne garde que "
                    + "les hôpitaux ayant au moins un lit libre dans cette spécialité", example = "TRAUMA")
            @RequestParam(required = false) String specialty) {
        return ResponseEntity.ok(hospitalService.findNearest(lat, lng, specialty));
    }

    // GET /api/hospitals/{id} -> 200 ou 404
    @GetMapping("/{id}")
    public ResponseEntity<HospitalResponse> findById(@PathVariable Long id) {
        return ResponseEntity.ok(hospitalService.findById(id));
    }

    // POST /api/hospitals -> 201 + en-tête Location, ou 400
    @PostMapping
    public ResponseEntity<HospitalResponse> create(@Valid @RequestBody HospitalRequest request) {
        HospitalResponse created = hospitalService.create(request);

        // Construit l'URL de la ressource créée, ex : http://localhost:8084/api/hospitals/5
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();

        return ResponseEntity.created(location).body(created);
    }

    // PUT /api/hospitals/{id} -> 200, 400 ou 404
    @PutMapping("/{id}")
    public ResponseEntity<HospitalResponse> update(@PathVariable Long id,
                                                   @Valid @RequestBody HospitalRequest request) {
        return ResponseEntity.ok(hospitalService.update(id, request));
    }

    // DELETE /api/hospitals/{id} -> 204 ou 404
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        hospitalService.delete(id);
        return ResponseEntity.noContent().build();
    }
}
