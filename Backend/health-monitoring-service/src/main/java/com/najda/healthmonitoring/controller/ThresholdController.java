package com.najda.healthmonitoring.controller;

import com.najda.healthmonitoring.dto.ThresholdRequest;
import com.najda.healthmonitoring.dto.ThresholdResponse;
import com.najda.healthmonitoring.entity.VitalThreshold;
import com.najda.healthmonitoring.service.ThresholdService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/thresholds")
@RequiredArgsConstructor
public class ThresholdController {

    private final ThresholdService thresholdService;

    /** 201 à la création, 200 au remplacement */
    @PutMapping("/{patientId}")
    public ResponseEntity<VitalThreshold> upsert(@PathVariable Long patientId,
                                                 @Valid @RequestBody ThresholdRequest request) {
        ThresholdService.SaveResult result = thresholdService.upsert(patientId, request);
        HttpStatus status = result.created() ? HttpStatus.CREATED : HttpStatus.OK;
        return ResponseEntity.status(status).body(result.threshold());
    }

    /** Toujours 200 : seuils personnalisés, ou seuils par défaut avec custom = false */
    @GetMapping("/{patientId}")
    public ThresholdResponse findByPatientId(@PathVariable Long patientId) {
        return thresholdService.findEffective(patientId);
    }

    @DeleteMapping("/{patientId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long patientId) {
        thresholdService.delete(patientId);
    }
}
