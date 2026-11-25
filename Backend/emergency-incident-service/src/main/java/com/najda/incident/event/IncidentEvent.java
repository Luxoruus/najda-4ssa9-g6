package com.najda.incident.event;

import java.time.Instant;

/**
 * Publie par ce service sur incident.events.
 * eventType : IncidentCreated, IncidentCancelled, IncidentClosed.
 * Format a valider avec Dispatch, Live Tracking, Hospital et Notification.
 */
public record IncidentEvent(
        String eventId, String eventType, Long incidentId, Long patientId, String priority, String reason,
        Double latitude, Double longitude, String requiredSpecialty, Instant occurredAt) {
}
