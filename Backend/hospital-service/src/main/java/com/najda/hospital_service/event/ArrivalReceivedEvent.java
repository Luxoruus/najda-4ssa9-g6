package com.najda.hospital_service.event;

import com.najda.hospital_service.entity.ArrivalStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement publié sur "hospital.events" (clé "hospital.arrival.received")
 * quand une arrivée d'urgence est créée à partir d'un événement RabbitMQ.
 */
public record ArrivalReceivedEvent(
        String eventId,
        String eventType,
        Instant occurredAt,
        Long hospitalId,
        String hospitalName,
        Long incidentId,
        Long patientId,
        Long dispatchId,
        String ambulanceId,
        String plateNumber,
        Integer etaMinutes,
        ArrivalStatus status
) {

    public static final String ROUTING_KEY = "hospital.arrival.received";
    public static final String EVENT_TYPE = "ArrivalReceived";

    // Crée l'événement avec un nouvel eventId (UUID) et la date courante
    public static ArrivalReceivedEvent of(Long hospitalId, String hospitalName, Long incidentId, Long patientId,
                                          Long dispatchId, String ambulanceId, String plateNumber,
                                          Integer etaMinutes, ArrivalStatus status) {
        return new ArrivalReceivedEvent(UUID.randomUUID().toString(), EVENT_TYPE, Instant.now(),
                hospitalId, hospitalName, incidentId, patientId, dispatchId, ambulanceId, plateNumber,
                etaMinutes, status);
    }
}
