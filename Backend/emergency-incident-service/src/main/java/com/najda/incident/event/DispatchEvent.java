package com.najda.incident.event;

import java.time.Instant;

/**
 * Evenements d'Ambulance & Dispatch (exchange dispatch.events) et EtaUpdated de Live Tracking.
 * eventType : AmbulanceAssigned, NoAmbulanceAvailable, AmbulanceOnSite, PatientTransportStarted,
 * PatientDelivered, DispatchCompleted, EtaUpdated.
 * FORMAT PROVISOIRE : a valider avec Meriem et Mohamed Dhia (les champs inconnus sont ignores).
 */
public record DispatchEvent(
        String eventId, String eventType, Long incidentId, Long ambulanceId, Long hospitalId,
        Integer etaMinutes, Instant occurredAt) {
}
