package com.najda.ambulancedispatch.event;

import com.najda.ambulancedispatch.config.RabbitConfig;
import com.najda.ambulancedispatch.entity.Dispatch;
import com.najda.ambulancedispatch.entity.DispatchStatus;
import com.najda.ambulancedispatch.entity.OutboxEvent;
import com.najda.ambulancedispatch.entity.PublishStatus;
import com.najda.ambulancedispatch.repository.OutboxEventRepository;
import com.najda.ambulancedispatch.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.UUID;

/**
 * Outbox-backed RabbitMQ publisher. Saves events locally first, then publishes to dispatch.events.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final OutboxEventRepository outboxEventRepository;
    private final ObjectMapper objectMapper;

    @Value("${najda.rabbitmq.publish-enabled:true}")
    private boolean publishEnabled;

    public OutboxEvent publishDispatchEvent(String eventType, String routingKey, Dispatch dispatch, String message) {
        String eventId = UUID.randomUUID().toString();
        Double ambulanceLat = dispatch.getAmbulance() != null
                ? GeoUtils.getLatitude(dispatch.getAmbulance().getLocation())
                : null;
        Double ambulanceLng = dispatch.getAmbulance() != null
                ? GeoUtils.getLongitude(dispatch.getAmbulance().getLocation())
                : null;
        boolean toHospital = "PatientTransportStarted".equals(eventType)
                || "PatientDelivered".equals(eventType)
                || dispatch.getStatus() == DispatchStatus.TRANSPORTING
                || dispatch.getStatus() == DispatchStatus.AT_HOSPITAL;
        boolean hasHospitalCoords = dispatch.getHospitalLat() != null && dispatch.getHospitalLng() != null;
        Double destinationLat = toHospital
                ? (hasHospitalCoords ? dispatch.getHospitalLat() : null)
                : dispatch.getPickupLat();
        Double destinationLng = toHospital
                ? (hasHospitalCoords ? dispatch.getHospitalLng() : null)
                : dispatch.getPickupLng();
        String reason = dispatch.getCancelReason() != null ? dispatch.getCancelReason() : message;

        DispatchEvent payload = new DispatchEvent(
                eventId,
                eventType,
                Instant.now(),
                dispatch.getPatientId(),
                dispatch.getId(),
                dispatch.getIncidentId(),
                dispatch.getAmbulance() != null ? dispatch.getAmbulance().getId() : null,
                dispatch.getAmbulance() != null ? dispatch.getAmbulance().getPlateNumber() : null,
                dispatch.getHospitalId(),
                dispatch.getHospitalName(),
                dispatch.getStatus(),
                dispatch.getEtaToPatientMinutes(),
                ambulanceLat,
                ambulanceLng,
                destinationLat,
                destinationLng,
                reason,
                message
        );
        return saveAndPublish(eventId, eventType, routingKey,
                dispatch.getPatientId(), dispatch.getId(), dispatch.getIncidentId(), payload);
    }

    public OutboxEvent publishNoAmbulanceAvailable(Long patientId, Long incidentId, String message) {
        String eventId = UUID.randomUUID().toString();
        DispatchEvent payload = new DispatchEvent(
                eventId,
                "NoAmbulanceAvailable",
                Instant.now(),
                patientId,
                null,
                incidentId,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                message,
                message
        );
        return saveAndPublish(eventId, "NoAmbulanceAvailable", RabbitConfig.RK_NO_AMBULANCE,
                patientId, null, incidentId, payload);
    }

    public boolean republish(OutboxEvent event) {
        if (!publishEnabled) {
            return false;
        }
        try {
            DispatchEvent payload = objectMapper.readValue(event.getPayloadJson(), DispatchEvent.class);
            rabbitTemplate.convertAndSend(RabbitConfig.DISPATCH_EXCHANGE, event.getRoutingKey(), payload);
            event.setPublishStatus(PublishStatus.PUBLISHED);
            outboxEventRepository.save(event);
            return true;
        } catch (Exception ex) {
            log.debug("RabbitMQ toujours indisponible pour republier {} : {}", event.getEventId(), ex.getMessage());
            return false;
        }
    }

    private OutboxEvent saveAndPublish(String eventId, String eventType, String routingKey,
                                       Long patientId, Long dispatchId, Long incidentId,
                                       DispatchEvent payload) {
        String json = serialize(payload);
        OutboxEvent outbox = new OutboxEvent(
                eventId,
                eventType,
                routingKey,
                patientId,
                dispatchId,
                incidentId,
                json,
                PublishStatus.PENDING_PUBLISH,
                Instant.now()
        );
        outbox = outboxEventRepository.save(outbox);

        if (!publishEnabled) {
            return outbox;
        }

        try {
            rabbitTemplate.convertAndSend(RabbitConfig.DISPATCH_EXCHANGE, routingKey, payload);
            outbox.setPublishStatus(PublishStatus.PUBLISHED);
            outbox = outboxEventRepository.save(outbox);
            log.info("Événement {} publié sur {} pour patientId={}", eventType, routingKey, patientId);
        } catch (Exception ex) {
            log.warn("RabbitMQ indisponible, événement {} gardé en PENDING_PUBLISH : {}", eventType, ex.getMessage());
        }
        return outbox;
    }

    private String serialize(DispatchEvent payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (Exception ex) {
            return "{\"eventId\":\"" + payload.eventId() + "\",\"eventType\":\"" + payload.eventType() + "\"}";
        }
    }
}
