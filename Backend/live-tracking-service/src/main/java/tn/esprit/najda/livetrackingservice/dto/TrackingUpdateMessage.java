package tn.esprit.najda.livetrackingservice.dto;

import java.time.Instant;

public record TrackingUpdateMessage(
        String messageType,       // CONNECTED, LOCATION_UPDATE, ETA_UPDATED, ARRIVED
        String entityType,        // AMBULANCE, PATIENT, SYSTEM
        String entityId,
        String incidentId,
        String dispatchId,
        Double latitude,
        Double longitude,
        Double speed,
        Double heading,
        Integer estimatedEtaSeconds,
        Boolean arrived,
        Instant occurredAt
) {}