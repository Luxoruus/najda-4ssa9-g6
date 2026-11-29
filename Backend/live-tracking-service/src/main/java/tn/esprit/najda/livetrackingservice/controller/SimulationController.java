package tn.esprit.najda.livetrackingservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.najda.livetrackingservice.dto.RouteResponse;
import tn.esprit.najda.livetrackingservice.dto.SimulateRouteRequest;
import tn.esprit.najda.livetrackingservice.service.GpsSimulationService;

@RestController
@RequestMapping("/api/v1/tracking/simulator")
@RequiredArgsConstructor
@Tag(name = "GPS Simulator (Dev)", description = "Simulate real-time ambulance movement along a calculated route")
public class SimulationController {

    private final GpsSimulationService simulationService;

    @PostMapping("/start")
    @Operation(summary = "Start simulating ambulance GPS movement along a route")
    public ResponseEntity<RouteResponse> startSimulation(@Valid @RequestBody SimulateRouteRequest request) {
        return ResponseEntity.ok(simulationService.startSimulation(request));
    }

    @PostMapping("/stop/{ambulanceId}")
    @Operation(summary = "Stop an active GPS simulation")
    public ResponseEntity<SimulationStopResponse> stopSimulation(@PathVariable String ambulanceId) {
        boolean stopped = simulationService.stopSimulation(ambulanceId);
        return ResponseEntity.ok(new SimulationStopResponse(ambulanceId, stopped));
    }

    public record SimulationStopResponse(String ambulanceId, boolean stopped) {}
}