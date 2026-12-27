package com.najda.healthmonitoring.service;

import com.najda.healthmonitoring.entity.Anomaly;
import com.najda.healthmonitoring.entity.AnomalyType;
import com.najda.healthmonitoring.entity.Measurement;
import com.najda.healthmonitoring.entity.PublishStatus;
import com.najda.healthmonitoring.entity.Severity;
import com.najda.healthmonitoring.entity.VitalThreshold;
import com.najda.healthmonitoring.event.EventPublisher;
import com.najda.healthmonitoring.repository.AnomalyRepository;
import com.najda.healthmonitoring.repository.MeasurementRepository;
import com.najda.healthmonitoring.repository.VitalThresholdRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Règles de détection (dossier technique, section 6.2) :
 * - chute (indicateur ou accélération >= 3 g) : anomalie CRITICAL immédiate ;
 * - signe vital : il faut 3 mesures anormales consécutives ;
 * - sauf valeur critique (SpO2 < 85 %, pouls < 40 ou > 150 bpm, température < 34 ou > 40 °C) : alerte immédiate ;
 * - même patient + même type : pas de nouvelle anomalie avant 5 minutes, sauf si la gravité augmente.
 */
@Service
@RequiredArgsConstructor
public class DetectionService {

    static final double FALL_ACCELERATION_G = 3.0;
    static final int CONSECUTIVE_ABNORMAL = 3;
    static final Duration COOLDOWN = Duration.ofMinutes(5);

    private final MeasurementRepository measurementRepository;
    private final VitalThresholdRepository thresholdRepository;
    private final AnomalyRepository anomalyRepository;
    private final EventPublisher eventPublisher;

    /** Analyse une mesure qui vient d'être enregistrée ; renvoie l'anomalie créée s'il y en a une */
    public Optional<Anomaly> analyze(Measurement measurement) {
        if (isFall(measurement)) {
            String details = measurement.isFallDetected()
                    ? "Chute signalée par l'appareil"
                    : "Accélération de " + measurement.getAcceleration() + " g";
            return raise(measurement, AnomalyType.FALL, Severity.CRITICAL, details);
        }

        VitalThreshold threshold = thresholdRepository.findById(measurement.getPatientId())
                .orElseGet(DetectionService::defaultThreshold);

        List<String> problems = abnormalities(measurement, threshold);
        if (problems.isEmpty()) {
            return Optional.empty();
        }

        Severity severity = vitalSeverity(measurement, threshold);

        // Une seule valeur anormale peut venir d'un capteur mal placé : on exige 3 mesures anormales de suite.
        // Exception : une valeur critique est un danger immédiat, l'alerte part dès la première mesure.
        if (severity != Severity.CRITICAL) {
            List<Measurement> lastMeasurements =
                    measurementRepository.findTop3ByPatientIdOrderByTimestampDesc(measurement.getPatientId());
            boolean allAbnormal = lastMeasurements.size() >= CONSECUTIVE_ABNORMAL
                    && lastMeasurements.stream().noneMatch(m -> abnormalities(m, threshold).isEmpty());
            if (!allAbnormal) {
                return Optional.empty();
            }
        }

        return raise(measurement, AnomalyType.VITAL_SIGN, severity, String.join(", ", problems));
    }

    private boolean isFall(Measurement m) {
        return m.isFallDetected()
                || (m.getAcceleration() != null && m.getAcceleration() >= FALL_ACCELERATION_G);
    }

    /** Liste des valeurs hors seuil (vide si la mesure est normale) */
    private List<String> abnormalities(Measurement m, VitalThreshold t) {
        List<String> problems = new ArrayList<>();
        if (m.getHeartRate() != null && m.getHeartRate() < t.getMinHeartRate()) {
            problems.add("pouls bas (" + m.getHeartRate() + " bpm)");
        }
        if (m.getHeartRate() != null && m.getHeartRate() > t.getMaxHeartRate()) {
            problems.add("pouls élevé (" + m.getHeartRate() + " bpm)");
        }
        if (m.getSpo2() != null && m.getSpo2() < t.getMinSpo2()) {
            problems.add("SpO2 basse (" + m.getSpo2() + " %)");
        }
        if (m.getTemperature() != null && m.getTemperature() < t.getMinTemperature()) {
            problems.add("température basse (" + m.getTemperature() + " °C)");
        }
        if (m.getTemperature() != null && m.getTemperature() > t.getMaxTemperature()) {
            problems.add("température élevée (" + m.getTemperature() + " °C)");
        }
        return problems;
    }

    private Severity vitalSeverity(Measurement m, VitalThreshold t) {
        Integer hr = m.getHeartRate();
        Integer spo2 = m.getSpo2();
        Double temp = m.getTemperature();
        if ((spo2 != null && spo2 < 85) || (hr != null && (hr < 40 || hr > 150))
                || (temp != null && (temp < 34 || temp > 40))) {
            return Severity.CRITICAL;
        }
        if (spo2 != null && spo2 < 90) {
            return Severity.HIGH;
        }
        return Severity.MEDIUM;
    }

    private Optional<Anomaly> raise(Measurement m, AnomalyType type, Severity severity, String details) {
        Instant now = Instant.now();

        // Anti-répétition : une anomalie du même type dans les 5 dernières minutes suffit, sauf aggravation
        Optional<Anomaly> recent = anomalyRepository
                .findFirstByPatientIdAndTypeAndDetectedAtAfterOrderByDetectedAtDesc(
                        m.getPatientId(), type, now.minus(COOLDOWN));
        if (recent.isPresent() && severity.compareTo(recent.get().getSeverity()) <= 0) {
            return Optional.empty();
        }

        Anomaly anomaly = anomalyRepository.save(Anomaly.builder()
                .patientId(m.getPatientId())
                .deviceId(m.getDeviceId())
                .measurementId(m.getId())
                .type(type)
                .severity(severity)
                .details(details)
                .latitude(m.getLatitude())
                .longitude(m.getLongitude())
                .detectedAt(now)
                .publishStatus(PublishStatus.PENDING_PUBLISH)
                .build());

        eventPublisher.publish(anomaly);
        return Optional.of(anomaly);
    }

    /** Seuils par défaut quand la personne n'a pas de seuils personnalisés */
    static VitalThreshold defaultThreshold() {
        return VitalThreshold.builder()
                .minHeartRate(50)
                .maxHeartRate(120)
                .minSpo2(92)
                .minTemperature(35.5)
                .maxTemperature(38.5)
                .build();
    }
}
