package com.najda.healthmonitoring.service;

import com.najda.healthmonitoring.dto.MeasurementRequest;
import com.najda.healthmonitoring.entity.Device;
import com.najda.healthmonitoring.entity.Measurement;
import com.najda.healthmonitoring.exception.BadRequestException;
import com.najda.healthmonitoring.exception.ResourceNotFoundException;
import com.najda.healthmonitoring.repository.DeviceRepository;
import com.najda.healthmonitoring.repository.MeasurementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class MeasurementService {

    private final MeasurementRepository measurementRepository;
    private final DeviceRepository deviceRepository;
    private final DetectionService detectionService;

    /** Résultat de l'enregistrement : created = false si la mesure existait déjà (doublon ignoré) */
    public record SaveResult(Measurement measurement, boolean created) {
    }

    public SaveResult create(MeasurementRequest request) {
        Device device = deviceRepository.findById(request.deviceId())
                .orElseThrow(() -> new ResourceNotFoundException("Appareil introuvable : " + request.deviceId()));
        if (!device.isActive()) {
            throw new BadRequestException("L'appareil " + device.getId() + " est désactivé");
        }

        // Même appareil + même horodatage : on renvoie la mesure existante (envoi idempotent)
        Optional<Measurement> existing = measurementRepository
                .findByDeviceIdAndTimestamp(device.getId(), request.timestamp());
        if (existing.isPresent()) {
            return new SaveResult(existing.get(), false);
        }

        Instant now = Instant.now();
        Measurement measurement = Measurement.builder()
                .deviceId(device.getId())
                .patientId(device.getPatientId())
                .timestamp(request.timestamp())
                .heartRate(request.heartRate())
                .spo2(request.spo2())
                .temperature(request.temperature())
                .acceleration(request.acceleration())
                .fallDetected(Boolean.TRUE.equals(request.fallDetected()))
                .latitude(request.latitude())
                .longitude(request.longitude())
                .receivedAt(now)
                .build();
        Measurement saved = measurementRepository.save(measurement);

        device.setLastSeenAt(now);
        deviceRepository.save(device);

        // Analyse à l'arrivée : chute, seuils vitaux, publication RabbitMQ
        detectionService.analyze(saved);
        return new SaveResult(saved, true);
    }

    /** Historique d'une personne ; par défaut les dernières 24 h */
    public List<Measurement> findHistory(Long patientId, Instant from, Instant to) {
        Instant end = to != null ? to : Instant.now();
        Instant start = from != null ? from : end.minus(24, ChronoUnit.HOURS);
        if (start.isAfter(end)) {
            throw new BadRequestException("La date de début doit précéder la date de fin");
        }
        return measurementRepository.findByPatientIdAndTimestampBetweenOrderByTimestampDesc(patientId, start, end);
    }

    public Measurement findLatest(Long patientId) {
        return measurementRepository.findFirstByPatientIdOrderByTimestampDesc(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Aucune mesure pour la personne " + patientId));
    }

    public Measurement findById(String id) {
        return measurementRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Mesure introuvable : " + id));
    }

    public void delete(String id) {
        measurementRepository.delete(findById(id));
    }
}
