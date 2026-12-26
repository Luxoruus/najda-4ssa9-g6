package com.najda.hospital_service.event;

import com.najda.hospital_service.entity.TransferStatus;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement publié sur "hospital.events" (clé "hospital.ehr.received")
 * quand un hôpital reçoit la transmission d'un dossier médical.
 */
public record EhrReceivedEvent(
        String eventId,
        String eventType,
        Instant occurredAt,
        Long hospitalId,
        String hospitalName,
        Long patientId,
        Long incidentId,
        String recordReference,
        Instant receivedAt,
        TransferStatus status
) {

    public static final String ROUTING_KEY = "hospital.ehr.received";
    public static final String EVENT_TYPE = "EhrReceived";

    // Crée l'événement avec un nouvel eventId (UUID) et la date courante
    public static EhrReceivedEvent of(Long hospitalId, String hospitalName, Long patientId, Long incidentId,
                                      String recordReference, Instant receivedAt, TransferStatus status) {
        return new EhrReceivedEvent(UUID.randomUUID().toString(), EVENT_TYPE, Instant.now(),
                hospitalId, hospitalName, patientId, incidentId, recordReference, receivedAt, status);
    }
}
