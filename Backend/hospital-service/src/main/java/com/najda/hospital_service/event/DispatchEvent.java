package com.najda.hospital_service.event;

import java.time.Instant;

/**
 * Événement publié par le service Dispatch sur l'exchange "dispatch.events".
 * Seuls les champs utiles au service hôpital sont déclarés ; les autres sont ignorés.
 * eventType : AmbulanceAssigned, PatientTransportStarted, PatientDelivered, DispatchCancelled...
 */
public record DispatchEvent(
        String eventId,
        String eventType,
        Long patientId,
        Long dispatchId,
        Long incidentId,
        String ambulanceId,
        String plateNumber,
        Long hospitalId,
        Integer etaMinutes,
        Instant occurredAt
) {
}
