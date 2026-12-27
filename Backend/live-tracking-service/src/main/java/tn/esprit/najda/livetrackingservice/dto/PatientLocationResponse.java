package tn.esprit.najda.livetrackingservice.dto;

import java.time.Instant;

public record PatientLocationResponse(
        String patientId,
        String deviceId,
        double latitude,
        double longitude,
        Instant lastUpdatedAt
) {}