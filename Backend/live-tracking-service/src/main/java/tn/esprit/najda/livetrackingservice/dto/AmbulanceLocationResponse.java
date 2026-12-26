package tn.esprit.najda.livetrackingservice.dto;

import tn.esprit.najda.livetrackingservice.model.TargetType;

import java.time.Instant;

public record AmbulanceLocationResponse(
        String ambulanceId,
        Double latitude,   // null until the first GPS fix
        Double longitude,  // null until the first GPS fix
        double speed,
        double heading,
        String destinationId,
        String activeIncidentId,
        String activeDispatchId,
        Integer estimatedEtaSeconds,
        boolean trackingActive,
        Instant lastUpdatedAt,
        TargetType targetType,        // current mission leg, null without a mission
        Double destinationLatitude,   // null without a destination
        Double destinationLongitude,
        Boolean arrivalNotified       // stays true from arrival until the next leg or mission
) {}