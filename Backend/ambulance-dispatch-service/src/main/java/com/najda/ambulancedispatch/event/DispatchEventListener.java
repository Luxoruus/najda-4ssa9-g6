package com.najda.ambulancedispatch.event;

import com.najda.ambulancedispatch.config.RabbitConfig;
import com.najda.ambulancedispatch.entity.ProcessedEvent;
import com.najda.ambulancedispatch.repository.ProcessedEventRepository;
import com.najda.ambulancedispatch.service.DispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

import java.time.Instant;

/**
 * Idempotent RabbitMQ consumers (ProcessedEvent prevents duplicate handling).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class DispatchEventListener {

    private final DispatchService dispatchService;
    private final ProcessedEventRepository processedEventRepository;

    @RabbitListener(queues = RabbitConfig.INCIDENT_QUEUE)
    public void onIncidentCreated(IncidentCreatedEvent event) {
        if (event == null || isDuplicate(event.eventId())) {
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

    public void onIncidentStatusChanged(IncidentStatusChangedEvent event) {
        if (event == null || isDuplicate(event.eventId())) {
            return;
        }
        if ("IncidentCancelled".equalsIgnoreCase(event.eventType())) {
            dispatchService.cancelByIncidentId(event.incidentId(), event.reason());
        } else if ("IncidentClosed".equalsIgnoreCase(event.eventType())) {
            dispatchService.completeByIncidentId(event.incidentId());
        }
        markProcessed(event.eventId(), event.eventType());
    }

    @RabbitListener(queues = RabbitConfig.TRACKING_QUEUE)
    public void onPositionUpdated(PositionUpdatedEvent event) {
        if (event == null || isDuplicate(event.eventId())) {
            return;
        }
        dispatchService.updateAmbulancePosition(event.ambulanceId(), event.latitude(), event.longitude());
        markProcessed(event.eventId(), "PositionUpdated");
    }

    public void onAmbulanceArrived(AmbulanceArrivedEvent event) {
        if (event == null || isDuplicate(event.eventId())) {
            return;
        }
        dispatchService.handleAmbulanceArrived(event.ambulanceId(), event.dispatchId(), event.targetType());
        markProcessed(event.eventId(), "AmbulanceArrived");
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
