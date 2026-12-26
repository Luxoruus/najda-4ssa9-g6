package tn.esprit.najda.livetrackingservice.dto;

import tn.esprit.najda.livetrackingservice.model.TargetType;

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
        Boolean arrived,              // true only on the message that reports the arrival
        Instant occurredAt,
        TargetType targetType,        // the four fields below are null for CONNECTED and patient messages
        Double destinationLatitude,
        Double destinationLongitude,
        Boolean arrivalNotified       // stays true from arrival until the next leg or mission
) {}