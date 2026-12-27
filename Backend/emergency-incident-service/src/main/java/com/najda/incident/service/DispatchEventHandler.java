package com.najda.incident.service;

import com.najda.incident.entity.Incident;
import com.najda.incident.entity.enums.IncidentStatus;
import com.najda.incident.event.DispatchEvent;
import com.najda.incident.repository.IncidentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Fait avancer l'incident a partir des evenements de Dispatch et de Live Tracking. */
@Slf4j
@Service
@RequiredArgsConstructor
public class DispatchEventHandler {

    private final IncidentRepository incidentRepository;
    private final IncidentService incidentService;
    private final IdempotencyService idempotencyService;

    @Transactional
    public void handle(DispatchEvent event) {
        if (!idempotencyService.markProcessed(event.eventId()) || event.incidentId() == null) {
            return;
        }
        Incident incident = incidentRepository.findById(event.incidentId()).orElse(null);
        if (incident == null) {
            log.warn("{} recu pour un incident inconnu ({})", event.eventType(), event.incidentId());
            return;
        }

        String type = event.eventType() == null ? "" : event.eventType();
        IncidentStatus target = switch (type) {
            case "AmbulanceAssigned" -> {
                incident.setAmbulanceId(event.ambulanceId());
                incident.setHospitalId(event.hospitalId());
                incident.setEtaMinutes(event.etaMinutes());
                yield IncidentStatus.DISPATCHED;
            }
            case "NoAmbulanceAvailable" -> IncidentStatus.WAITING_AMBULANCE;
            case "AmbulanceOnSite" -> IncidentStatus.ON_SITE;
            case "PatientTransportStarted" -> IncidentStatus.TRANSPORTING;
            case "PatientDelivered" -> IncidentStatus.AT_HOSPITAL;
            case "EtaUpdated" -> {
                Integer minutes = event.etaMinutes() != null ? event.etaMinutes()
                        : event.etaSeconds() == null ? null : (event.etaSeconds() + 59) / 60;
                if (incident.getStatus().isActive() && minutes != null) {
                    incident.setEtaMinutes(minutes);
                }
                yield null;   // pas de changement de statut
            }
            default -> null;  // DispatchCompleted et autres : la cloture reste une action de l'operateur
        };

        if (target == null || target == incident.getStatus()) {
            return;
        }
        if (!incident.getStatus().canMoveTo(target)) {
            // evenement en retard (ex. incident deja annule) : on l'ignore pour ne pas bloquer la file
            log.warn("{} ignore : incident {} est {}", type, incident.getId(), incident.getStatus());
            return;
        }
        incidentService.changeStatus(incident, target, null, type);
    }
}
