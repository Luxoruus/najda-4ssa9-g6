package com.najda.healthmonitoring.controller;

import com.najda.healthmonitoring.dto.SosRequest;
import com.najda.healthmonitoring.entity.Anomaly;
import com.najda.healthmonitoring.security.PatientAccess;
import com.najda.healthmonitoring.service.AnomalyService;
import com.najda.healthmonitoring.service.DeviceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AnomalyController {

    private final AnomalyService anomalyService;
    private final DeviceService deviceService;
    private final PatientAccess patientAccess;

    @GetMapping("/anomalies")
    public List<Anomaly> findAll(@RequestParam(required = false) Long patientId) {
        return anomalyService.findAll(patientId);
    }

    @GetMapping("/anomalies/{id}")
    public Anomaly findById(@PathVariable String id) {
        return anomalyService.findById(id);
    }

    /** 202 : l'alerte est acceptée, sa suite est gérée par le service Incident */
    @PostMapping("/sos")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public Anomaly triggerSos(@Valid @RequestBody SosRequest request) {
        // une personne âgée ne peut déclencher un SOS qu'avec sa propre montre
        patientAccess.check(deviceService.findById(request.deviceId()).getPatientId());
        return anomalyService.triggerSos(request.deviceId());
    }
}
