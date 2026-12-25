package com.najda.incident.service;

import com.najda.incident.client.LiveTrackingClient;
import com.najda.incident.client.PatientClient;
import com.najda.incident.dto.*;
import com.najda.incident.entity.Incident;
import com.najda.incident.entity.IncidentStatusHistory;
import com.najda.incident.entity.enums.IncidentStatus;
import com.najda.incident.entity.enums.Priority;
import com.najda.incident.event.OutboxEventPublisher;
import com.najda.incident.exception.ConflictException;
import com.najda.incident.exception.ResourceNotFoundException;
import com.najda.incident.repository.IncidentRepository;
import com.najda.incident.repository.IncidentStatusHistoryRepository;
import com.najda.incident.security.CurrentUser;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

/**
 * Cycle de vie de l'incident. Ce service ne choisit ni l'ambulance ni l'hopital :
 * il fait avancer l'incident a partir des evenements d'Ambulance & Dispatch et en garde l'historique.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class IncidentService {

    public static final String BY_SYSTEM = "SYSTEM";
    public static final String BY_OPERATOR = "OPERATOR";

    private static final EnumSet<IncidentStatus> FINAL_STATUSES = EnumSet.of(IncidentStatus.CLOSED, IncidentStatus.CANCELLED);

    private final IncidentRepository incidentRepository;
    private final IncidentStatusHistoryRepository historyRepository;
    private final PatientClient patientClient;
    private final LiveTrackingClient liveTrackingClient;
    private final OutboxEventPublisher outboxPublisher;

    // ------------------------------------------------------------------ creation

    /** Creation manuelle par l'operateur : pas d'attente. */
    @Transactional
    public Incident createManual(CreateIncidentRequest request) {
        return create(request.patientId(), null, request.priority(), request.reason(),
                request.latitude(), request.longitude(), CurrentUser.nameOr(BY_OPERATOR));
    }

    /**
     * Cree l'incident (OPEN), copie le dossier medical depuis Patient, trace l'historique
     * et enregistre IncidentCreated dans l'outbox. Un seul incident actif par patient, sinon 409.
     */
    @Transactional
    public Incident create(Long patientId, Long alertId, Priority priority, String reason,
                           Double latitude, Double longitude, String createdBy) {
        if (findActive(patientId).isPresent()) {
            throw new ConflictException("Le patient " + patientId + " a deja un incident en cours");
        }

        Incident incident = new Incident();
        incident.setPatientId(patientId);
        incident.setAlertId(alertId);
        incident.setPriority(priority);
        incident.setReason(reason);
        incident.setLatitude(latitude);
        incident.setLongitude(longitude);
        copyMedicalRecord(incident);

        incident = incidentRepository.save(incident);
        addHistory(incident, null, IncidentStatus.OPEN, reason, createdBy);
        outboxPublisher.incidentCreated(incident);
        log.info("Incident {} cree pour le patient {} ({})", incident.getId(), patientId, priority);
        return incident;
    }

    /** Appel synchrone (OpenFeign + circuit breaker). Si Patient ne repond pas, le fallback renvoie null. */
    private void copyMedicalRecord(Incident incident) {
        MedicalRecordDto record = patientClient.getMedicalRecord(incident.getPatientId());
        if (record == null) {
            incident.setMedicalRecordAvailable(false);
            return;
        }
        incident.setMedicalRecordAvailable(true);
        incident.setBloodType(record.bloodType());
        incident.setAllergies(record.allergies());
        incident.setMedicalNotes(record.medicalNotes());
    }

    // ------------------------------------------------------------------ lecture

    @Transactional(readOnly = true)
    public List<Incident> list(IncidentStatus status, Priority priority) {
        if (status != null && priority != null) {
            return incidentRepository.findByStatusAndPriorityOrderByCreatedAtDesc(status, priority);
        }
        if (status != null) {
            return incidentRepository.findByStatusOrderByCreatedAtDesc(status);
        }
        if (priority != null) {
            return incidentRepository.findByPriorityOrderByCreatedAtDesc(priority);
        }
        return incidentRepository.findAllByOrderByCreatedAtDesc();
    }

    @Transactional(readOnly = true)
    public Incident get(Long id) {
        return incidentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Incident " + id + " introuvable"));
    }

    /** Fiche avec la position de l'ambulance ; sans position si Live Tracking ne repond pas. */
    @Transactional(readOnly = true)
    public IncidentResponse getDetails(Long id) {
        Incident incident = get(id);
        AmbulanceLocation location = null;
        if (incident.getAmbulanceId() != null && incident.getStatus().isActive()) {
            location = liveTrackingClient.getAmbulanceLocation(incident.getAmbulanceId());
        }
        return IncidentResponse.from(incident, location);
    }

    @Transactional(readOnly = true)
    public List<StatusHistoryResponse> history(Long id) {
        get(id);
        return historyRepository.findByIncidentIdOrderByChangedAtAsc(id).stream()
                .map(StatusHistoryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<Incident> findActive(Long patientId) {
        return incidentRepository.findFirstByPatientIdAndStatusNotIn(patientId, FINAL_STATUSES);
    }

    // ------------------------------------------------------------------ actions operateur

    @Transactional
    public Incident changePriority(Long id, Priority priority) {
        Incident incident = get(id);
        if (!incident.getStatus().isActive()) {
            throw new ConflictException("Incident " + id + " deja termine (" + incident.getStatus() + ")");
        }
        incident.setPriority(priority);
        return incident;
    }

    @Transactional
    public Incident cancel(Long id, String reason) {
        Incident incident = changeStatus(get(id), IncidentStatus.CANCELLED, reason, CurrentUser.nameOr(BY_OPERATOR));
        outboxPublisher.incidentCancelled(incident);
        return incident;
    }

    @Transactional
    public Incident close(Long id, String reason) {
        Incident incident = changeStatus(get(id), IncidentStatus.CLOSED, reason, CurrentUser.nameOr(BY_OPERATOR));
        outboxPublisher.incidentClosed(incident);
        return incident;
    }

    // ------------------------------------------------------------------ transitions

    /**
     * Seul point de changement de statut : verifie la transition (sinon 409),
     * met a jour le statut et ajoute une ligne d'historique.
     */
    @Transactional
    public Incident changeStatus(Incident incident, IncidentStatus newStatus, String reason, String changedBy) {
        IncidentStatus current = incident.getStatus();
        if (!current.canMoveTo(newStatus)) {
            throw new ConflictException("Transition interdite : " + current + " -> " + newStatus);
        }
        incident.setStatus(newStatus);
        incident.setUpdatedAt(Instant.now());
        if (!newStatus.isActive()) {
            incident.setClosedAt(Instant.now());
        }
        addHistory(incident, current, newStatus, reason, changedBy);
        return incident;
    }

    private void addHistory(Incident incident, IncidentStatus from, IncidentStatus to, String reason, String changedBy) {
        IncidentStatusHistory h = new IncidentStatusHistory();
        h.setIncidentId(incident.getId());
        h.setFromStatus(from);
        h.setToStatus(to);
        h.setReason(reason);
        h.setChangedBy(changedBy);
        h.setChangedAt(Instant.now());
        historyRepository.save(h);
    }
}
