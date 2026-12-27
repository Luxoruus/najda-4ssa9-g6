package com.najda.incident.service;

import com.najda.incident.entity.Incident;
import com.najda.incident.entity.enums.IncidentStatus;
import com.najda.incident.repository.IncidentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Taches planifiees : delai de 30 s des alertes et attente d'ambulance de 60 s. */
@Slf4j
@Component
@RequiredArgsConstructor
public class IncidentScheduler {

    private static final long AMBULANCE_TIMEOUT_SECONDS = 60;

    private final AlertService alertService;
    private final IncidentService incidentService;
    private final IncidentRepository incidentRepository;

    @Scheduled(fixedDelay = 5000)
    public void confirmExpiredAlerts() {
        alertService.confirmExpiredAlerts();
    }

    @Scheduled(fixedDelay = 10000)
    @Transactional
    public void flagIncidentsWithoutAmbulance() {
        Instant limit = Instant.now().minusSeconds(AMBULANCE_TIMEOUT_SECONDS);
        for (Incident incident : incidentRepository.findByStatusAndCreatedAtBefore(IncidentStatus.OPEN, limit)) {
            incidentService.changeStatus(incident, IncidentStatus.WAITING_AMBULANCE,
                    "Aucune ambulance affectee apres " + AMBULANCE_TIMEOUT_SECONDS + " s", IncidentService.BY_SYSTEM);
            log.warn("Incident {} sans ambulance : l'operateur doit etre alerte", incident.getId());
        }
    }
}
