package com.najda.incident.event;

import java.time.Instant;

/**
 * Evenements d'Ambulance & Dispatch (exchange dispatch.events, record DispatchEvent de Meriem)
 * et EtaUpdated de Live Tracking (exchange tracking.events, record EtaUpdatedEvent de Mohamed Dhia).
 * eventType : AmbulanceAssigned, NoAmbulanceAvailable, AmbulanceOnSite, PatientTransportStarted,
 * PatientDelivered, DispatchCompleted, DispatchCancelled, EtaUpdated.
 * Dispatch envoie etaMinutes, Live Tracking envoie etaSeconds. Les autres champs sont ignores.
 */
public record DispatchEvent(
        String eventId, String eventType, Long incidentId, Long patientId, Long dispatchId,
        Long ambulanceId, Long hospitalId, String hospitalName,
        Integer etaMinutes, Integer etaSeconds, Instant occurredAt) {
}
