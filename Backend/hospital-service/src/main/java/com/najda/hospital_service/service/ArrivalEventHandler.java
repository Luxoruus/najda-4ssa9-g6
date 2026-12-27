package com.najda.hospital_service.service;

import com.najda.hospital_service.entity.ArrivalStatus;
import com.najda.hospital_service.entity.EmergencyArrival;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.event.ArrivalReceivedEvent;
import com.najda.hospital_service.event.DispatchEvent;
import com.najda.hospital_service.event.EtaUpdatedEvent;
import com.najda.hospital_service.event.IncidentEvent;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * Met à jour le tableau des arrivées d'urgence à partir des événements RabbitMQ
 * des services Dispatch, Live Tracking et Incident.
 *
 * Règles communes :
 * - un événement déjà traité (même eventId) est ignoré ;
 * - les statuts ARRIVED et CANCELLED sont finaux : un événement en retard ne les modifie pas ;
 * - les types d'événements non gérés sont ignorés ;
 * - updatedAt est mis à jour à chaque changement.
 * Chaque méthode handle s'exécute dans une seule transaction (idempotence comprise).
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ArrivalEventHandler {

    // Types d'événements gérés
    static final String AMBULANCE_ASSIGNED = "AmbulanceAssigned";
    static final String PATIENT_TRANSPORT_STARTED = "PatientTransportStarted";
    static final String PATIENT_DELIVERED = "PatientDelivered";
    static final String DISPATCH_CANCELLED = "DispatchCancelled";
    static final String ETA_UPDATED = "EtaUpdated";
    static final String INCIDENT_CANCELLED = "IncidentCancelled";
    static final String INCIDENT_CLOSED = "IncidentClosed";

    // Motif enregistré quand l'événement ne le précise pas (la colonne reason est obligatoire)
    static final String UNKNOWN_REASON = "Non précisé";

    private final EmergencyArrivalRepository emergencyArrivalRepository;
    private final HospitalRepository hospitalRepository;
    private final ProcessedEventService processedEventService;
    private final OutboxService outboxService;

    // ===================== Événements du dispatch =====================

    public void handle(DispatchEvent event) {
        if (!processedEventService.markProcessed(event.eventId())) {
            log.info("Événement {} déjà traité : ignoré", event.eventId());
            return;
        }
        String type = event.eventType() == null ? "" : event.eventType();
        switch (type) {
            case AMBULANCE_ASSIGNED -> onAmbulanceAssigned(event);
            case PATIENT_TRANSPORT_STARTED -> onTransportStarted(event);
            case PATIENT_DELIVERED -> onFinalDispatchStatus(event, ArrivalStatus.ARRIVED);
            case DISPATCH_CANCELLED -> onFinalDispatchStatus(event, ArrivalStatus.CANCELLED);
            default -> log.debug("Événement dispatch de type '{}' ignoré", event.eventType());
        }
    }

    // Ambulance affectée : création de l'arrivée en ANNOUNCED,
    // ou mise à jour des informations si elle existe déjà (réaffectation), sans changer le statut
    private void onAmbulanceAssigned(DispatchEvent event) {
        if (!isUsable(event)) {
            return; // événement inexploitable, déjà signalé dans les logs
        }
        Optional<EmergencyArrival> existing = findDispatchArrival(event);
        if (existing.isPresent()) {
            EmergencyArrival arrival = existing.get();
            if (isFinal(arrival)) {
                logLateEvent(event.eventType(), arrival);
                return;
            }
            applyDispatchDetails(arrival, event);
            save(arrival);
        } else {
            createArrival(event, ArrivalStatus.ANNOUNCED);
        }
    }

    // Transport commencé : passage en EN_ROUTE (l'arrivée est créée si elle manque)
    private void onTransportStarted(DispatchEvent event) {
        if (!isUsable(event)) {
            return;
        }
        Optional<EmergencyArrival> existing = findDispatchArrival(event);
        if (existing.isEmpty()) {
            createArrival(event, ArrivalStatus.EN_ROUTE);
            return;
        }
        EmergencyArrival arrival = existing.get();
        if (isFinal(arrival)) {
            logLateEvent(event.eventType(), arrival);
            return;
        }
        applyDispatchDetails(arrival, event);
        arrival.setStatus(ArrivalStatus.EN_ROUTE);
        save(arrival);
    }

    // Patient livré (ARRIVED, ETA 0) ou dispatch annulé (CANCELLED) : l'arrivée doit exister
    private void onFinalDispatchStatus(DispatchEvent event, ArrivalStatus status) {
        if (!isUsable(event)) {
            return;
        }
        Optional<EmergencyArrival> existing = findDispatchArrival(event);
        if (existing.isEmpty()) {
            log.warn("{} : aucune arrivée pour l'hôpital {} et l'incident {}, ignoré",
                    event.eventType(), event.hospitalId(), event.incidentId());
            return;
        }
        EmergencyArrival arrival = existing.get();
        if (isFinal(arrival)) {
            logLateEvent(event.eventType(), arrival);
            return;
        }
        arrival.setStatus(status);
        if (status == ArrivalStatus.ARRIVED) {
            arrival.setEtaMinutes(0);
        }
        save(arrival);
    }

    // ===================== Événements du suivi en direct =====================

    public void handle(EtaUpdatedEvent event) {
        if (!processedEventService.markProcessed(event.eventId())) {
            log.info("Événement {} déjà traité : ignoré", event.eventId());
            return;
        }
        if (!ETA_UPDATED.equals(event.eventType())) {
            log.debug("Événement de suivi de type '{}' ignoré", event.eventType());
            return;
        }
        if (event.incidentId() == null || event.etaSeconds() == null) {
            log.warn("EtaUpdated sans incidentId ou sans etaSeconds : ignoré (eventId {})", event.eventId());
            return;
        }

        // Avec un hôpital : son arrivée seulement ; sans hôpital : toutes les arrivées de l'incident
        List<EmergencyArrival> arrivals = event.hospitalId() != null
                ? emergencyArrivalRepository.findByHospitalIdAndIncidentId(event.hospitalId(), event.incidentId())
                        .stream().toList()
                : emergencyArrivalRepository.findByIncidentId(event.incidentId());

        int etaMinutes = secondsToMinutesRoundedUp(event.etaSeconds());
        for (EmergencyArrival arrival : arrivals) {
            // Avant EN_ROUTE, l'ETA concerne le trajet vers le patient, pas vers l'hôpital
            if (arrival.getStatus() != ArrivalStatus.EN_ROUTE) {
                log.debug("EtaUpdated ignoré pour l'arrivée {} (statut {})", arrival.getId(), arrival.getStatus());
                continue;
            }
            arrival.setEtaMinutes(etaMinutes);
            save(arrival);
        }
    }

    // ===================== Événements des incidents =====================

    public void handle(IncidentEvent event) {
        if (!processedEventService.markProcessed(event.eventId())) {
            log.info("Événement {} déjà traité : ignoré", event.eventId());
            return;
        }
        // Incident annulé ou clôturé : même traitement. Les autres types ne changent pas le tableau.
        if (!INCIDENT_CANCELLED.equals(event.eventType()) && !INCIDENT_CLOSED.equals(event.eventType())) {
            log.debug("Événement incident de type '{}' ignoré", event.eventType());
            return;
        }
        if (event.incidentId() == null) {
            log.warn("{} sans incidentId : ignoré (eventId {})", event.eventType(), event.eventId());
            return;
        }

        // Pas d'hospitalId dans cet événement : on annule toutes les arrivées non finales
        // (ANNOUNCED ou EN_ROUTE) de l'incident ; ARRIVED et CANCELLED restent inchangées
        for (EmergencyArrival arrival : emergencyArrivalRepository.findByIncidentId(event.incidentId())) {
            if (isFinal(arrival)) {
                logLateEvent(event.eventType(), arrival);
                continue;
            }
            arrival.setStatus(ArrivalStatus.CANCELLED);
            save(arrival);
        }
    }

    // ===================== Méthodes utilitaires =====================

    // Un événement du dispatch est exploitable s'il a un hôpital et un incident,
    // et si l'hôpital existe. Sinon il est ignoré avec un avertissement.
    private boolean isUsable(DispatchEvent event) {
        if (event.hospitalId() == null || event.incidentId() == null) {
            log.warn("{} sans hospitalId ou sans incidentId : ignoré (eventId {})",
                    event.eventType(), event.eventId());
            return false;
        }
        if (!hospitalRepository.existsById(event.hospitalId())) {
            log.warn("{} : hôpital {} inconnu, ignoré (eventId {})",
                    event.eventType(), event.hospitalId(), event.eventId());
            return false;
        }
        return true;
    }

    // L'arrivée (hôpital, incident) d'un événement du dispatch, si elle existe
    private Optional<EmergencyArrival> findDispatchArrival(DispatchEvent event) {
        return emergencyArrivalRepository.findByHospitalIdAndIncidentId(event.hospitalId(), event.incidentId());
    }

    // Crée une nouvelle arrivée à partir d'un événement du dispatch
    private void createArrival(DispatchEvent event, ArrivalStatus status) {
        // patientId est obligatoire en base : sans lui, on ne peut pas créer la ligne
        if (event.patientId() == null) {
            log.warn("{} sans patientId : impossible de créer l'arrivée (incident {}), ignoré",
                    event.eventType(), event.incidentId());
            return;
        }
        Hospital hospital = hospitalRepository.getReferenceById(event.hospitalId());

        EmergencyArrival arrival = new EmergencyArrival();
        arrival.setHospital(hospital);
        arrival.setIncidentId(event.incidentId());
        arrival.setReason(UNKNOWN_REASON);
        arrival.setStatus(status);
        applyDispatchDetails(arrival, event);
        save(arrival);
        log.info("Arrivée créée : hôpital {}, incident {}, statut {}",
                event.hospitalId(), event.incidentId(), status);

        // Événement ArrivalReceived écrit dans l'outbox, dans la même transaction que la création.
        // ambulanceId est repris tel qu'il est arrivé (texte), comme dans les événements du dispatch.
        ArrivalReceivedEvent received = ArrivalReceivedEvent.of(event.hospitalId(), hospital.getName(),
                arrival.getIncidentId(), arrival.getPatientId(), arrival.getDispatchId(),
                event.ambulanceId(), arrival.getPlateNumber(), arrival.getEtaMinutes(), arrival.getStatus());
        outboxService.enqueue(ArrivalReceivedEvent.ROUTING_KEY, received.eventId(), received);
    }

    // Recopie les informations du dispatch présentes dans l'événement (les valeurs nulles ne
    // remplacent pas les valeurs déjà connues)
    private void applyDispatchDetails(EmergencyArrival arrival, DispatchEvent event) {
        if (event.patientId() != null) {
            arrival.setPatientId(event.patientId());
        }
        if (event.dispatchId() != null) {
            arrival.setDispatchId(event.dispatchId());
        }
        if (event.ambulanceId() != null) {
            arrival.setAmbulanceId(parseAmbulanceId(event.ambulanceId()));
        }
        if (event.plateNumber() != null) {
            arrival.setPlateNumber(event.plateNumber());
        }
        if (event.etaMinutes() != null) {
            arrival.setEtaMinutes(event.etaMinutes());
        }
    }

    // L'événement transporte ambulanceId en texte, la colonne est numérique.
    // Un identifiant non numérique est remplacé par null (la plaque reste disponible).
    private Long parseAmbulanceId(String ambulanceId) {
        try {
            return Long.valueOf(ambulanceId.trim());
        } catch (NumberFormatException ex) {
            log.warn("ambulanceId non numérique '{}' : non enregistré", ambulanceId);
            return null;
        }
    }

    // Conversion secondes -> minutes, arrondie à la minute supérieure (61 s -> 2 min)
    static int secondsToMinutesRoundedUp(int seconds) {
        if (seconds <= 0) {
            return 0;
        }
        return (seconds + 59) / 60;
    }

    private boolean isFinal(EmergencyArrival arrival) {
        return arrival.getStatus() == ArrivalStatus.ARRIVED || arrival.getStatus() == ArrivalStatus.CANCELLED;
    }

    private void logLateEvent(String eventType, EmergencyArrival arrival) {
        log.info("{} reçu pour l'arrivée {} déjà en statut final {} : ignoré",
                eventType, arrival.getId(), arrival.getStatus());
    }

    // Enregistre l'arrivée en mettant à jour updatedAt
    private void save(EmergencyArrival arrival) {
        arrival.setUpdatedAt(LocalDateTime.now());
        emergencyArrivalRepository.save(arrival);
    }
}
