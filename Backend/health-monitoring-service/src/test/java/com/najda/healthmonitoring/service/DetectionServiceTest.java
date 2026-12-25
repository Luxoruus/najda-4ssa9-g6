package com.najda.healthmonitoring.service;

import com.najda.healthmonitoring.entity.Anomaly;
import com.najda.healthmonitoring.entity.AnomalyType;
import com.najda.healthmonitoring.entity.Measurement;
import com.najda.healthmonitoring.entity.Severity;
import com.najda.healthmonitoring.entity.VitalThreshold;
import com.najda.healthmonitoring.event.EventPublisher;
import com.najda.healthmonitoring.repository.AnomalyRepository;
import com.najda.healthmonitoring.repository.MeasurementRepository;
import com.najda.healthmonitoring.repository.VitalThresholdRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires des règles de détection (dossier technique, section 6.2).
 * Les dépôts MongoDB et RabbitMQ sont simulés (Mockito) : aucune base ni broker n'est nécessaire.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DetectionServiceTest {

    private static final Long PATIENT = 1L;

    @Mock private MeasurementRepository measurementRepository;
    @Mock private VitalThresholdRepository thresholdRepository;
    @Mock private AnomalyRepository anomalyRepository;
    @Mock private EventPublisher eventPublisher;

    @InjectMocks private DetectionService detectionService;

    @BeforeEach
    void setUp() {
        // Pas de seuils personnalisés : seuils par défaut (pouls 50-120, SpO2 >= 92, température 35,5-38,5)
        when(thresholdRepository.findById(anyLong())).thenReturn(Optional.empty());
        // Aucune anomalie récente : pas d'anti-répétition
        when(anomalyRepository.findFirstByPatientIdAndTypeAndDetectedAtAfterOrderByDetectedAtDesc(
                anyLong(), any(), any())).thenReturn(Optional.empty());
        // save renvoie l'anomalie reçue
        when(anomalyRepository.save(any(Anomaly.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    private static Measurement normal() {
        return Measurement.builder()
                .id("m-1").patientId(PATIENT).deviceId("SIM-001").timestamp(Instant.now())
                .heartRate(75).spo2(97).temperature(36.8).acceleration(1.0).fallDetected(false)
                .build();
    }

    @Test
    @DisplayName("Une mesure normale ne crée aucune anomalie")
    void normalMeasurement_noAnomaly() {
        assertThat(detectionService.analyze(normal())).isEmpty();
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    @DisplayName("Chute signalée par la montre : anomalie FALL critique, publiée sur RabbitMQ")
    void fallFlag_raisesCriticalFall() {
        Measurement m = normal();
        m.setFallDetected(true);

        Optional<Anomaly> anomaly = detectionService.analyze(m);

        assertThat(anomaly).isPresent();
        assertThat(anomaly.get().getType()).isEqualTo(AnomalyType.FALL);
        assertThat(anomaly.get().getSeverity()).isEqualTo(Severity.CRITICAL);
        verify(eventPublisher).publish(anomaly.get());
    }

    @Test
    @DisplayName("Accélération de 3 g ou plus : chute détectée")
    void highAcceleration_raisesFall() {
        Measurement m = normal();
        m.setAcceleration(3.2);

        Optional<Anomaly> anomaly = detectionService.analyze(m);

        assertThat(anomaly).isPresent();
        assertThat(anomaly.get().getType()).isEqualTo(AnomalyType.FALL);
    }

    @Test
    @DisplayName("Valeur critique (SpO2 < 85 %) : alerte dès la première mesure")
    void criticalValue_raisesImmediately() {
        Measurement m = normal();
        m.setSpo2(82);

        Optional<Anomaly> anomaly = detectionService.analyze(m);

        assertThat(anomaly).isPresent();
        assertThat(anomaly.get().getType()).isEqualTo(AnomalyType.VITAL_SIGN);
        assertThat(anomaly.get().getSeverity()).isEqualTo(Severity.CRITICAL);
        // Pas besoin de consulter les mesures précédentes pour une valeur critique
        verify(measurementRepository, never()).findTop3ByPatientIdOrderByTimestampDesc(anyLong());
    }

    @Test
    @DisplayName("Une seule mesure anormale non critique : pas d'alerte (capteur peut-être mal placé)")
    void singleAbnormal_noAnomaly() {
        Measurement abnormal = normal();
        abnormal.setHeartRate(130);
        when(measurementRepository.findTop3ByPatientIdOrderByTimestampDesc(PATIENT))
                .thenReturn(List.of(abnormal, normal(), normal()));

        assertThat(detectionService.analyze(abnormal)).isEmpty();
        verify(anomalyRepository, never()).save(any());
    }

    @Test
    @DisplayName("3 mesures anormales consécutives : anomalie VITAL_SIGN")
    void threeConsecutiveAbnormal_raisesVitalSign() {
        Measurement abnormal = normal();
        abnormal.setHeartRate(130);
        when(measurementRepository.findTop3ByPatientIdOrderByTimestampDesc(PATIENT))
                .thenReturn(List.of(abnormal, abnormal, abnormal));

        Optional<Anomaly> anomaly = detectionService.analyze(abnormal);

        assertThat(anomaly).isPresent();
        assertThat(anomaly.get().getType()).isEqualTo(AnomalyType.VITAL_SIGN);
        assertThat(anomaly.get().getSeverity()).isEqualTo(Severity.MEDIUM);
        assertThat(anomaly.get().getDetails()).contains("pouls élevé");
    }

    @Test
    @DisplayName("Anti-répétition : même type et même gravité dans les 5 minutes, pas de nouvelle anomalie")
    void cooldown_sameSeverity_noNewAnomaly() {
        Anomaly recent = Anomaly.builder()
                .patientId(PATIENT).type(AnomalyType.FALL).severity(Severity.CRITICAL)
                .detectedAt(Instant.now().minusSeconds(60)).build();
        when(anomalyRepository.findFirstByPatientIdAndTypeAndDetectedAtAfterOrderByDetectedAtDesc(
                eq(PATIENT), eq(AnomalyType.FALL), any())).thenReturn(Optional.of(recent));
        Measurement m = normal();
        m.setFallDetected(true);

        assertThat(detectionService.analyze(m)).isEmpty();
        verify(eventPublisher, never()).publish(any());
    }

    @Test
    @DisplayName("Anti-répétition levée si la gravité augmente")
    void cooldown_higherSeverity_newAnomaly() {
        Anomaly recent = Anomaly.builder()
                .patientId(PATIENT).type(AnomalyType.VITAL_SIGN).severity(Severity.MEDIUM)
                .detectedAt(Instant.now().minusSeconds(60)).build();
        when(anomalyRepository.findFirstByPatientIdAndTypeAndDetectedAtAfterOrderByDetectedAtDesc(
                eq(PATIENT), eq(AnomalyType.VITAL_SIGN), any())).thenReturn(Optional.of(recent));
        Measurement m = normal();
        m.setSpo2(80); // critique

        Optional<Anomaly> anomaly = detectionService.analyze(m);

        assertThat(anomaly).isPresent();
        assertThat(anomaly.get().getSeverity()).isEqualTo(Severity.CRITICAL);
    }

    @Test
    @DisplayName("Seuils personnalisés : ils remplacent les seuils par défaut")
    void customThreshold_isUsed() {
        VitalThreshold custom = VitalThreshold.builder()
                .patientId(PATIENT).minHeartRate(50).maxHeartRate(100)
                .minSpo2(92).minTemperature(35.5).maxTemperature(38.5).build();
        when(thresholdRepository.findById(PATIENT)).thenReturn(Optional.of(custom));
        Measurement m = normal();
        m.setHeartRate(110); // normal avec les seuils par défaut (120), anormal ici (100)
        when(measurementRepository.findTop3ByPatientIdOrderByTimestampDesc(PATIENT))
                .thenReturn(List.of(m, m, m));

        assertThat(detectionService.analyze(m)).isPresent();
    }
}
