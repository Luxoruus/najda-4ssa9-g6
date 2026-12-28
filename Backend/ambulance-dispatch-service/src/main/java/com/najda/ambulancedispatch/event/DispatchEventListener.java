package com.najda.ambulancedispatch.event;

import com.najda.ambulancedispatch.config.RabbitConfig;
import com.najda.ambulancedispatch.entity.ProcessedEvent;
import com.najda.ambulancedispatch.repository.ProcessedEventRepository;
import com.najda.ambulancedispatch.service.DispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Idempotent RabbitMQ consumers (ProcessedEvent prevents duplicate handling).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DispatchEventListener {

    private static final int ARRIVAL_ATTEMPTS = 5;

    private final DispatchService dispatchService;
    private final ProcessedEventRepository processedEventRepository;

    @RabbitListener(queues = RabbitConfig.INCIDENT_QUEUE)
    public void onIncidentCreated(IncidentCreatedEvent event) {
        if (event == null || isDuplicate(event.eventId())) {
            return;
        }
        if (event.patientId() == null || event.latitude() == null || event.longitude() == null) {
            log.warn("IncidentCreated ignoré (champs obligatoires manquants: patientId/lat/lng): {}", event);
            markProcessed(event.eventId(), "IncidentCreated");
            return;
        }
        try {
            dispatchService.autoDispatchFromEvent(event);
            markProcessed(event.eventId(), "IncidentCreated");
        } catch (Exception ex) {
            log.warn("Auto-dispatch différé pour patientId={}: {}", event.patientId(), ex.getMessage());
            markProcessed(event.eventId(), "IncidentCreated");
        }
    }

    @RabbitListener(queues = RabbitConfig.INCIDENT_STATUS_QUEUE)
    public void onIncidentStatusChanged(IncidentStatusChangedEvent event) {
        if (event == null || isDuplicate(event.eventId())) {
            return;
        }
        if (event.incidentId() == null) {
            log.warn("IncidentStatusChanged ignoré (incidentId manquant): {}", event);
            markProcessed(event.eventId(), event.eventType() != null ? event.eventType() : "IncidentStatusChanged");
            return;
        }
        if ("IncidentCancelled".equalsIgnoreCase(event.eventType())) {
            dispatchService.cancelByIncidentId(event.incidentId(), event.reason());
        } else if ("IncidentClosed".equalsIgnoreCase(event.eventType())) {
            dispatchService.completeByIncidentId(event.incidentId());
        }
        markProcessed(event.eventId(), event.eventType() != null ? event.eventType() : "IncidentStatusChanged");
    }

    @RabbitListener(queues = RabbitConfig.TRACKING_QUEUE)
    public void onPositionUpdated(PositionUpdatedEvent event) {
        if (event == null || isDuplicate(event.eventId())) {
            return;
        }
        if (event.ambulanceId() == null || event.latitude() == null || event.longitude() == null) {
            log.warn("PositionUpdated ignoré (champs obligatoires manquants): {}", event);
            markProcessed(event.eventId(), "PositionUpdated");
            return;
        }
        dispatchService.updateAmbulancePosition(event.ambulanceId(), event.latitude(), event.longitude());
        markProcessed(event.eventId(), "PositionUpdated");
    }

    @RabbitListener(queues = RabbitConfig.ARRIVAL_QUEUE)
    public void onAmbulanceArrived(AmbulanceArrivedEvent event) {
        if (event == null || isDuplicate(event.eventId())) {
            return;
        }
        if (event.ambulanceId() == null && event.dispatchId() == null && event.incidentId() == null) {
            log.warn("AmbulanceArrived ignoré (identifiants manquants): {}", event);
            markProcessed(event.eventId(), "AmbulanceArrived");
            return;
        }
        applyArrival(event);
        markProcessed(event.eventId(), "AmbulanceArrived");
    }

    /**
     * Les positions arrivent en continu et modifient la même ambulance : en cas de conflit de
     * version, l'arrivée est rejouée dans une nouvelle transaction. Si tous les essais échouent,
     * l'exception remonte et RabbitMQ redélivre le message (aucune arrivée n'est perdue).
     */
    private void applyArrival(AmbulanceArrivedEvent event) {
        for (int attempt = 1; ; attempt++) {
            try {
                dispatchService.handleAmbulanceArrived(
                        event.ambulanceId(),
                        event.dispatchId(),
                        event.incidentId(),
                        event.targetType(),
                        event.destinationId()
                );
                return;
            } catch (OptimisticLockingFailureException ex) {
                if (attempt >= ARRIVAL_ATTEMPTS) {
                    throw ex;
                }
                log.info("Conflit d'écriture sur l'arrivée (essai {}/{}) : {}", attempt, ARRIVAL_ATTEMPTS, ex.getMessage());
            }
        }
    }

    private boolean isDuplicate(String eventId) {
        return eventId != null && !eventId.isBlank() && processedEventRepository.existsByEventId(eventId);
    }

    private void markProcessed(String eventId, String eventType) {
        if (eventId != null && !eventId.isBlank() && !processedEventRepository.existsByEventId(eventId)) {
            processedEventRepository.save(new ProcessedEvent(eventId, eventType, Instant.now()));
        }
    }
}
