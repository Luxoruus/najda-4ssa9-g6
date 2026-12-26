package com.najda.incident.dto;

import java.time.Instant;
import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/** Position renvoyee par Live Tracking (GET /api/v1/tracking/ambulances/{id}/location). */
@JsonIgnoreProperties(ignoreUnknown = true)
public record AmbulanceLocation(
        String ambulanceId, Double latitude, Double longitude, Double speed,
        Integer estimatedEtaSeconds,
        @JsonAlias("lastUpdatedAt") Instant updatedAt) {
}
