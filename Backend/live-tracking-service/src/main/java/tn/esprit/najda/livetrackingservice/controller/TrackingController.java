package tn.esprit.najda.livetrackingservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import tn.esprit.najda.livetrackingservice.dto.*;
import tn.esprit.najda.livetrackingservice.service.GpsSimulationService;
import tn.esprit.najda.livetrackingservice.service.TrackingService;

import java.util.List;

@Validated
@RestController
@RequestMapping("/api/v1/tracking")
@RequiredArgsConstructor
@Tag(name = "Live Tracking", description = "Real-time GPS tracking, geospatial proximity search, and route/ETA calculation")
public class TrackingController {

    private final TrackingService trackingService;
    private final GpsSimulationService simulationService;

    @GetMapping("/ambulances/{ambulanceId}/location")
    @Operation(summary = "Get current location of an ambulance")
    public ResponseEntity<AmbulanceLocationResponse> getAmbulanceLocation(@PathVariable String ambulanceId) {
        return ResponseEntity.ok(trackingService.getAmbulanceLocation(ambulanceId));
    }

    @PutMapping("/ambulances/{ambulanceId}/location")
    @Operation(summary = "Update an ambulance's live GPS location")
    public ResponseEntity<AmbulanceLocationResponse> updateAmbulanceLocation(
            @PathVariable String ambulanceId,
            @Valid @RequestBody UpdateAmbulanceLocationRequest request
    ) {
        // a manual position replaces the simulation, whose next step would otherwise overwrite it
        simulationService.stopSimulation(ambulanceId);
        return ResponseEntity.ok(trackingService.updateAmbulanceLocation(ambulanceId, request));
    }

    @GetMapping("/ambulances/nearest")
    @Operation(summary = "Find nearest ambulances within a radius (meters)")
    public ResponseEntity<List<NearestAmbulanceResponse>> getNearestAmbulances(
            @RequestParam @DecimalMin("-90.0") @DecimalMax("90.0") double latitude,
            @RequestParam @DecimalMin("-180.0") @DecimalMax("180.0") double longitude,
            @RequestParam(defaultValue = "5000") @Positive double radius,
            @RequestParam(defaultValue = "5") @Min(1) @Max(50) int limit
    ) {
        return ResponseEntity.ok(trackingService.calculateNearestAmbulances(latitude, longitude, radius, limit));
    }

    @PostMapping("/routes/calculate")
    @Operation(summary = "Calculate driving route and ETA between origin and destination")
    public ResponseEntity<RouteResponse> calculateRoute(@Valid @RequestBody RouteCalculationRequest request) {
        return ResponseEntity.ok(trackingService.calculateRoute(request));
    }

    @GetMapping("/patients/{patientId}/location")
    @Operation(summary = "Get last known location of a patient")
    public ResponseEntity<PatientLocationResponse> getPatientLocation(@PathVariable String patientId) {
        return ResponseEntity.ok(trackingService.getPatientLocation(patientId));
    }

    @PutMapping("/patients/{patientId}/location")
    @Operation(summary = "Update a patient's live GPS location")
    public ResponseEntity<PatientLocationResponse> updatePatientLocation(
            @PathVariable String patientId,
            @Valid @RequestBody UpdatePatientLocationRequest request
    ) {
        return ResponseEntity.ok(trackingService.updatePatientLocation(patientId, request));
    }
}