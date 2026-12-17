package com.najda.hospital_service.service;

import com.najda.hospital_service.client.HealthMonitoringClient;
import com.najda.hospital_service.dto.MeasurementResponse;
import com.najda.hospital_service.entity.ArrivalStatus;
import com.najda.hospital_service.entity.EmergencyArrival;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import feign.FeignException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Lecture périodique des derniers signes vitaux auprès du service Health Monitoring,
 * pour les arrivées en attente (ANNOUNCED ou EN_ROUTE).
 *
 * En cas d'échec (404, service arrêté, timeout), l'ancienne valeur est conservée et
 * les autres arrivées sont traitées normalement. clinicalSuspicion n'est jamais modifié.
 * Désactivable avec hospital.vitals.enabled=false (VITALS_ENABLED=false).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "hospital.vitals.enabled", havingValue = "true", matchIfMissing = true)
public class VitalSignsPoller {

    // Seules ces arrivées sont interrogées : ARRIVED et CANCELLED sont des états finaux
    static final List<ArrivalStatus> ACTIVE_STATUSES = List.of(ArrivalStatus.ANNOUNCED, ArrivalStatus.EN_ROUTE);

    private final EmergencyArrivalRepository emergencyArrivalRepository;
    private final HealthMonitoringClient healthMonitoringClient;

    @Scheduled(fixedDelayString = "${hospital.vitals.fixed-delay-ms:30000}")
    public void refreshVitalSigns() {
        List<EmergencyArrival> arrivals;
        try {
            arrivals = emergencyArrivalRepository.findByStatusIn(ACTIVE_STATUSES);
        } catch (Exception ex) {
            // Ex : base indisponible. Nouvel essai au prochain passage.
            log.warn("Signes vitaux : lecture des arrivées impossible ({})", ex.getClass().getSimpleName());
            return;
        }
        for (EmergencyArrival arrival : arrivals) {
            refresh(arrival);
        }
    }

    // Traite une seule arrivée. Aucune exception ne sort de cette méthode.
    private void refresh(EmergencyArrival arrival) {
        try {
            MeasurementResponse measurement = healthMonitoringClient.latest(arrival.getPatientId());
            if (measurement == null || measurement.heartRate() == null || measurement.spo2() == null) {
                return; // mesure incomplète : on garde l'ancienne valeur
            }
            String vitalSigns = "Pouls " + measurement.heartRate() + ", SpO2 " + measurement.spo2() + " %";
            if (vitalSigns.equals(arrival.getLastVitalSigns())) {
                return; // rien de nouveau : pas d'écriture inutile en base
            }
            emergencyArrivalRepository.updateVitalSigns(
                    arrival.getId(), vitalSigns, LocalDateTime.now(), ACTIVE_STATUSES);
        } catch (FeignException.NotFound ex) {
            // Cas normal : le patient n'a encore aucune mesure
            log.debug("Signes vitaux : aucune mesure pour l'arrivée {}", arrival.getId());
        } catch (Exception ex) {
            // Service arrêté, timeout, réponse illisible... : un seul avertissement court, sans trace de pile
            log.warn("Signes vitaux : échec pour l'arrivée {} ({}), ancienne valeur conservée",
                    arrival.getId(), ex.getClass().getSimpleName());
        }
    }
}
