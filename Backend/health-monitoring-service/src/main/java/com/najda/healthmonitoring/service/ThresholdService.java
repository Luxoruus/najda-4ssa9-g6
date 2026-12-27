package com.najda.healthmonitoring.service;

import com.najda.healthmonitoring.dto.ThresholdResponse;
import com.najda.healthmonitoring.dto.ThresholdRequest;
import com.najda.healthmonitoring.entity.VitalThreshold;
import com.najda.healthmonitoring.exception.BadRequestException;
import com.najda.healthmonitoring.exception.ResourceNotFoundException;
import com.najda.healthmonitoring.repository.VitalThresholdRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class ThresholdService {

    private final VitalThresholdRepository thresholdRepository;

    public record SaveResult(VitalThreshold threshold, boolean created) {
    }

    /** Crée ou remplace les seuils d'une personne (PUT idempotent) */
    public SaveResult upsert(Long patientId, ThresholdRequest request) {
        if (request.minHeartRate() >= request.maxHeartRate()) {
            throw new BadRequestException("minHeartRate doit être inférieur à maxHeartRate");
        }
        if (request.minTemperature() >= request.maxTemperature()) {
            throw new BadRequestException("minTemperature doit être inférieure à maxTemperature");
        }
        boolean created = !thresholdRepository.existsById(patientId);
        VitalThreshold threshold = VitalThreshold.builder()
                .patientId(patientId)
                .minHeartRate(request.minHeartRate())
                .maxHeartRate(request.maxHeartRate())
                .minSpo2(request.minSpo2())
                .minTemperature(request.minTemperature())
                .maxTemperature(request.maxTemperature())
                .updatedAt(Instant.now())
                .build();
        return new SaveResult(thresholdRepository.save(threshold), created);
    }

    public VitalThreshold findByPatientId(Long patientId) {
        return thresholdRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucun seuil défini pour la personne " + patientId));
    }

    /** Seuils appliqués à la personne : personnalisés, sinon ceux par défaut de la détection */
    public ThresholdResponse findEffective(Long patientId) {
        return thresholdRepository.findById(patientId)
                .map(t -> ThresholdResponse.of(patientId, t, true))
                .orElseGet(() -> ThresholdResponse.of(patientId, DetectionService.defaultThreshold(), false));
    }

    public void delete(Long patientId) {
        thresholdRepository.delete(findByPatientId(patientId));
    }
}
