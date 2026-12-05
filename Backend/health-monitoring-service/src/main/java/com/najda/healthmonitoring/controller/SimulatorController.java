package com.najda.healthmonitoring.controller;

import com.najda.healthmonitoring.dto.SimulationRequest;
import com.najda.healthmonitoring.dto.SimulationStatus;
import com.najda.healthmonitoring.service.SimulatorService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Simulateur de montre connectée (démo et tests de la chaîne d'urgence) */
@RestController
@RequestMapping("/api/v1/simulator")
@RequiredArgsConstructor
public class SimulatorController {

    private final SimulatorService simulatorService;

    /** Démarre la simulation d'un appareil ; rappeler avec un autre scénario pour le changer */
    @PostMapping("/start")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SimulationStatus start(@Valid @RequestBody SimulationRequest request) {
        return simulatorService.start(request);
    }

    @PostMapping("/stop/{deviceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void stop(@PathVariable String deviceId) {
        simulatorService.stop(deviceId);
    }

    @GetMapping
    public List<SimulationStatus> findAll() {
        return simulatorService.findAll();
    }
}
