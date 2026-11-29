package com.najda.ambulancedispatch.controller;

import com.najda.ambulancedispatch.dto.*;
import com.najda.ambulancedispatch.entity.AmbulanceStatus;
import com.najda.ambulancedispatch.entity.AmbulanceType;
import com.najda.ambulancedispatch.service.AmbulanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/ambulances")
@RequiredArgsConstructor
@Tag(name = "1. Ambulances", description = "Gestion de la flotte d'ambulances (PostGIS) et recherche de proximité")
public class AmbulanceController {

    private final AmbulanceService ambulanceService;

    @GetMapping
    @Operation(summary = "Lister et filtrer les ambulances")
    public List<AmbulanceResponse> list(
            @RequestParam(required = false) AmbulanceStatus status,
            @RequestParam(required = false) AmbulanceType type) {
        return ambulanceService.search(status, type);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une ambulance par son ID")
    public AmbulanceResponse getById(@PathVariable Long id) {
        return ambulanceService.findById(id);
    }

    @GetMapping("/nearest")
    @Operation(summary = "Rechercher les ambulances disponibles les plus proches")
    public List<NearestAmbulanceResponse> findNearest(
            @RequestParam double lat,
            @RequestParam double lng,
            @RequestParam(defaultValue = "25.0") double radiusKm,
            @RequestParam(required = false) AmbulanceType type,
            @RequestParam(defaultValue = "false") boolean onlyWithActiveCrew) {
        return ambulanceService.findNearest(lat, lng, radiusKm, type, onlyWithActiveCrew);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Ajouter une ambulance à la flotte")
    public AmbulanceResponse create(@Valid @RequestBody AmbulanceRequest request) {
        return ambulanceService.create(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Modifier une ambulance")
    public AmbulanceResponse update(@PathVariable Long id, @Valid @RequestBody AmbulanceRequest request) {
        return ambulanceService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Changer le statut d'une ambulance (AVAILABLE, BUSY, OFFLINE)")
    public AmbulanceResponse updateStatus(@PathVariable Long id, @Valid @RequestBody AmbulanceStatusRequest request) {
        return ambulanceService.updateStatus(id, request.status());
    }

    @PatchMapping("/{id}/location")
    @Operation(summary = "Mettre à jour la position GPS (Point PostGIS) et recalculer l'ETA")
    public AmbulanceResponse updateLocation(@PathVariable Long id, @Valid @RequestBody LocationUpdateRequest request) {
        return ambulanceService.updateLocation(id, request);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Supprimer une ambulance")
    public void delete(@PathVariable Long id) {
        ambulanceService.delete(id);
    }
}
