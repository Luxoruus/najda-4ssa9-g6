package com.najda.incident.service;

import com.najda.incident.entity.Alert;
import com.najda.incident.entity.Incident;
import com.najda.incident.entity.enums.AlertSource;
import com.najda.incident.entity.enums.AlertStatus;
import com.najda.incident.entity.enums.Priority;
import com.najda.incident.event.MonitoringEvent;
import com.najda.incident.exception.ConflictException;
import com.najda.incident.exception.ResourceNotFoundException;
import com.najda.incident.repository.AlertRepository;
import com.najda.incident.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Alertes recues de Health Monitoring.
 * - la personne a 30 s pour annuler ;
 * - un SOS est confirme tout de suite ;
 * - si le patient a deja un incident actif, l'alerte est fusionnee (MERGED).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AlertService {

    private static final long CANCELLATION_DELAY_SECONDS = 30;

    private final AlertRepository alertRepository;
    private final IncidentService incidentService;
    private final IdempotencyService idempotencyService;

    // ------------------------------------------------------------------ reception

    @Transactional
    public void handleMonitoringEvent(MonitoringEvent event) {
        // 1-2. Doublon (Health Monitoring republie apres une panne de RabbitMQ) : on ignore
        if (!idempotencyService.markProcessed(event.eventId())) {
            log.debug("Evenement {} deja traite", event.eventId());
            return;
        }

        AlertSource source = toSource(event.eventType());
        Instant now = Instant.now();

        Alert alert = new Alert();
        alert.setSourceEventId(event.eventId());
        alert.setPatientId(event.patientId());
        alert.setDeviceId(event.deviceId());
        alert.setSource(source);
        alert.setSeverity(toPriority(event.severity(), source));
        alert.setDetails(event.details());
        alert.setLatitude(event.latitude());
        alert.setLongitude(event.longitude());
        alert.setCreatedAt(now);
        alert.setExpiresAt(now.plusSeconds(CANCELLATION_DELAY_SECONDS));

        // 3. Patient deja pris en charge : alerte MERGED, pas de nouvel incident
        Optional<Incident> active = incidentService.findActive(event.patientId());
        if (active.isPresent()) {
            alert.setStatus(AlertStatus.MERGED);
            alert.setIncidentId(active.get().getId());
            alertRepository.save(alert);
            log.info("{} du patient {} fusionne avec l'incident {}", event.eventType(), event.patientId(), active.get().getId());
            return;
        }

        alert = alertRepository.save(alert);

        // 4. SOS : incident immediat
        if (source == AlertSource.SOS) {
            confirmInternal(alert, IncidentService.BY_SYSTEM);
            return;
        }
        // 5. Sinon : PENDING, la tache planifiee creera l'incident apres 30 s
        log.info("Alerte {} PENDING pour le patient {}", alert.getId(), alert.getPatientId());
    }

    // ------------------------------------------------------------------ API

    @Transactional(readOnly = true)
    public List<Alert> list(AlertStatus status) {
        return status == null
                ? alertRepository.findAllByOrderByCreatedAtDesc()
                : alertRepository.findByStatusOrderByCreatedAtDesc(status);
    }

    @Transactional(readOnly = true)
    public Alert get(Long id) {
        return alertRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Alerte " + id + " introuvable"));
    }

    /** Confirmation par l'operateur avant la fin des 30 s. */
    @Transactional
    public Alert confirm(Long id) {
        return confirmInternal(getPending(id), CurrentUser.nameOr(IncidentService.BY_OPERATOR));
    }

    /** « Je vais bien » ou annulation par l'operateur. */
    @Transactional
    public Alert cancel(Long id) {
        Alert alert = getPending(id);
        alert.setStatus(AlertStatus.CANCELLED);
        return alert;
    }

    /** Appele toutes les 5 s : alertes PENDING dont les 30 s sont ecoulees -> incident. */
    @Transactional
    public void confirmExpiredAlerts() {
        for (Alert alert : alertRepository.findByStatusAndExpiresAtBefore(AlertStatus.PENDING, Instant.now())) {
            // Un incident a pu etre cree entre-temps (SOS, operateur) : on fusionne au lieu d'echouer
            Optional<Incident> active = incidentService.findActive(alert.getPatientId());
            if (active.isPresent()) {
                alert.setStatus(AlertStatus.MERGED);
                alert.setIncidentId(active.get().getId());
            } else {
                confirmInternal(alert, IncidentService.BY_SYSTEM);
            }
        }
    }

    // ------------------------------------------------------------------ interne

    private Alert confirmInternal(Alert alert, String by) {
        Incident incident = incidentService.create(alert.getPatientId(), alert.getId(), alert.getSeverity(),
                reasonOf(alert), alert.getLatitude(), alert.getLongitude(), by);
        alert.setStatus(AlertStatus.CONFIRMED);
        alert.setIncidentId(incident.getId());
        return alert;
    }

    private Alert getPending(Long id) {
        Alert alert = get(id);
        if (alert.getStatus() != AlertStatus.PENDING) {
            throw new ConflictException("Alerte " + id + " deja traitee (" + alert.getStatus() + ")");
        }
        return alert;
    }

    private static AlertSource toSource(String eventType) {
        if ("FallDetected".equals(eventType)) {
            return AlertSource.FALL;
        }
        if ("SosTriggered".equals(eventType)) {
            return AlertSource.SOS;
        }
        return AlertSource.VITAL_SIGN;
    }

    private static Priority toPriority(String severity, AlertSource source) {
        if (severity != null) {
            try {
                return Priority.valueOf(severity.toUpperCase());
            } catch (IllegalArgumentException ignored) {
                // valeur inconnue : priorite par defaut ci-dessous
            }
        }
        return source == AlertSource.VITAL_SIGN ? Priority.HIGH : Priority.CRITICAL;
    }

    private static String reasonOf(Alert alert) {
        String label = switch (alert.getSource()) {
            case FALL -> "Chute detectee";
            case VITAL_SIGN -> "Signe vital anormal";
            case SOS -> "SOS declenche";
            case OPERATOR -> "Alerte operateur";
        };
        return alert.getDetails() == null ? label : label + " : " + alert.getDetails();
    }
}
