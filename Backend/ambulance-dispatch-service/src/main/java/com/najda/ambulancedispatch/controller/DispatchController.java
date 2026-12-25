package com.najda.ambulancedispatch.controller;
import com.najda.ambulancedispatch.security.PatientAccess;
import com.najda.ambulancedispatch.dto.*;
import com.najda.ambulancedispatch.entity.DispatchStatus;
import com.najda.ambulancedispatch.service.DispatchService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/dispatches")
@RequiredArgsConstructor
@Tag(name = "3. Dispatches", description = "Affectation centrée sur le patient (patientId), cycle de vie et statistiques")
public class DispatchController {

    private final DispatchService dispatchService;
    private final PatientAccess patientAccess;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Affectation manuelle par l'opérateur (lie une ambulance au patientId)")
    public DispatchResponse manualDispatch(@Valid @RequestBody ManualDispatchRequest request) {
        return dispatchService.manualDispatch(request);
    }

    @PostMapping("/auto")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Affectation automatique PostGIS (5/10/25/50 km) + hôpital recommandé + itinéraire")
    public DispatchResponse autoDispatch(@Valid @RequestBody AutoDispatchRequest request) {
        return dispatchService.autoDispatch(request);
    }

    @GetMapping
    @Operation(summary = "Lister et filtrer les missions (status, patientId, ambulanceId, hospitalId, incidentId)")
    public List<DispatchResponse> list(
            @RequestParam(required = false) DispatchStatus status,
            @RequestParam(required = false) Long patientId,
            @RequestParam(required = false) Long ambulanceId,
            @RequestParam(required = false) Long hospitalId,
            @RequestParam(required = false) Long incidentId) {
        return dispatchService.search(status, patientId, ambulanceId, hospitalId, incidentId);
    }

    @GetMapping("/current")
    @Operation(summary = "Mission courante de l'ambulancier (ambulanceId ou paramedicUserId)")
    public DispatchResponse getCurrent(
            @RequestParam(required = false) Long ambulanceId,
            @RequestParam(required = false) String paramedicUserId) {
        return dispatchService.findCurrentForParamedic(ambulanceId, paramedicUserId);
    }

    @GetMapping("/patient/{patientId}")
    @Operation(summary = "Toutes les missions d'un patient donné (Patient au centre)")
    public List<DispatchResponse> getByPatient(@PathVariable Long patientId) {
        patientAccess.check(patientId);
        return dispatchService.findByPatientId(patientId);
    }

    @GetMapping("/patient/{patientId}/active")
    @Operation(summary = "Mission active en cours pour un patient donné")
    public DispatchResponse getActiveByPatient(@PathVariable Long patientId) {
        patientAccess.check(patientId);
        return dispatchService.findActiveByPatientId(patientId);
    }
    @GetMapping("/stats")
    @Operation(summary = "Statistiques de la flotte et des interventions")
    public DispatchStatsResponse getStats() {
        return dispatchService.getStats();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Consulter une mission par son ID")
    public DispatchResponse getById(@PathVariable Long id) {
        return dispatchService.findById(id);
    }

    @GetMapping("/{id}/routes")
    @Operation(summary = "Consulter les trajets calculés (TO_PATIENT, TO_HOSPITAL)")
    public List<RouteResponse> getRoutes(@PathVariable Long id) {
        return dispatchService.getRoutes(id);
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Avancer la mission (ASSIGNED -> EN_ROUTE -> ON_SITE -> TRANSPORTING -> AT_HOSPITAL -> COMPLETED)")
    public DispatchResponse updateStatus(@PathVariable Long id, @Valid @RequestBody DispatchStatusRequest request) {
        return dispatchService.updateStatus(id, request.status());
    }

    @PatchMapping("/{id}/reassign/{newAmbulanceId}")
    @Operation(summary = "Réaffecter une mission à une autre ambulance disponible (opérateur)")
    public DispatchResponse reassign(@PathVariable Long id, @PathVariable Long newAmbulanceId) {
        return dispatchService.reassignAmbulance(id, newAmbulanceId);
    }

    @PostMapping("/{id}/cancel")
    @Operation(summary = "Annuler une mission et libérer l'ambulance")
    public DispatchResponse cancel(@PathVariable Long id, @Valid @RequestBody DispatchCancelRequest request) {
        return dispatchService.cancel(id, request.reason());
    }
}
