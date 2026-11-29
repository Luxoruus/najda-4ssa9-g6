package com.najda.healthmonitoring.service;

import com.najda.healthmonitoring.entity.Anomaly;
import com.najda.healthmonitoring.entity.AnomalyType;
import com.najda.healthmonitoring.entity.Device;
import com.najda.healthmonitoring.entity.PublishStatus;
import com.najda.healthmonitoring.entity.Severity;
import com.najda.healthmonitoring.event.EventPublisher;
import com.najda.healthmonitoring.exception.BadRequestException;
import com.najda.healthmonitoring.exception.ResourceNotFoundException;
import com.najda.healthmonitoring.repository.AnomalyRepository;
import com.najda.healthmonitoring.repository.DeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class AnomalyService {

    private final AnomalyRepository anomalyRepository;
    private final DeviceRepository deviceRepository;
    private final EventPublisher eventPublisher;

    public List<Anomaly> findAll(Long patientId) {
        return patientId == null
                ? anomalyRepository.findAllByOrderByDetectedAtDesc()
                : anomalyRepository.findByPatientIdOrderByDetectedAtDesc(patientId);
    }

    public Anomaly findById(String id) {
        return anomalyRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Anomalie introuvable : " + id));
    }

    /** SOS manuel : anomalie CRITICAL immédiate */
    public Anomaly triggerSos(String deviceId) {
        Device device = deviceRepository.findById(deviceId)
                .orElseThrow(() -> new ResourceNotFoundException("Appareil introuvable : " + deviceId));
        if (!device.isActive()) {
            throw new BadRequestException("L'appareil " + deviceId + " est désactivé");
        }
        Anomaly anomaly = Anomaly.builder()
                .patientId(device.getPatientId())
                .deviceId(deviceId)
                .type(AnomalyType.SOS)
                .severity(Severity.CRITICAL)
                .details("SOS déclenché manuellement")
                .detectedAt(Instant.now())
                .publishStatus(PublishStatus.PENDING_PUBLISH)
                .build();
        Anomaly saved = anomalyRepository.save(anomaly);
        // Publie SosTriggered ; si RabbitMQ est arrêté, l'anomalie reste en PENDING_PUBLISH
        eventPublisher.publish(saved);
        return saved;
    }
}
