package com.najda.healthmonitoring.controller;

import com.najda.healthmonitoring.dto.MeasurementRequest;
import com.najda.healthmonitoring.entity.Measurement;
import com.najda.healthmonitoring.service.MeasurementService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/v1/measurements")
@RequiredArgsConstructor
public class MeasurementController {

    private final MeasurementService measurementService;

    /** 201 pour une nouvelle mesure, 200 si elle avait déjà été reçue */
    @PostMapping
    public ResponseEntity<Measurement> create(@Valid @RequestBody MeasurementRequest request) {
        MeasurementService.SaveResult result = measurementService.create(request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.measurement());
    }

    @GetMapping
    public List<Measurement> findHistory(
            @RequestParam Long patientId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to) {
        return measurementService.findHistory(patientId, from, to);
    }

    @GetMapping("/latest")
    public Measurement findLatest(@RequestParam Long patientId) {
        return measurementService.findLatest(patientId);
    }

    @GetMapping("/{id}")
    public Measurement findById(@PathVariable String id) {
        return measurementService.findById(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        measurementService.delete(id);
    }
}
