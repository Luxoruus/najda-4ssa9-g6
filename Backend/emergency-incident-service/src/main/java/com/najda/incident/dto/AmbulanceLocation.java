package com.najda.incident.dto;

import java.time.Instant;

/** Position renvoyee par Live Tracking (GET /api/v1/tracking/ambulances/{id}/location). */
public record AmbulanceLocation(Long ambulanceId, Double latitude, Double longitude, Instant updatedAt) {
}
