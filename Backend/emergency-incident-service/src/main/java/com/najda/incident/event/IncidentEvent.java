package com.najda.incident.event;

import java.time.Instant;

/**
 * Publie par ce service sur incident.events (incident.created, incident.cancelled, incident.closed).
 * Champs alignes sur les consommateurs :
 * - Ambulance & Dispatch : IncidentCreatedEvent (patientId, incidentId, latitude, longitude, address,
 *   severity, requiredType, requiredSpecialty) et IncidentStatusChangedEvent (eventType, incidentId,
 *   patientId, reason)
 * - Live Tracking : IncidentEndedEvent (eventType, incidentId, reason, occurredAt)
 * Chaque consommateur ignore les champs qui ne le concernent pas.
 */
public record IncidentEvent(
        String eventId, String eventType, Long incidentId, Long patientId,
        Double latitude, Double longitude, String address,
        String severity, String requiredType, String requiredSpecialty,
        String reason, Instant occurredAt) {
}
