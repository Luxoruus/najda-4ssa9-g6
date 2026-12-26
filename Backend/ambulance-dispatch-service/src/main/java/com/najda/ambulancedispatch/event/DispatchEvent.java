package com.najda.ambulancedispatch.event;

import com.najda.ambulancedispatch.entity.DispatchStatus;

import java.time.Instant;

/**
 * Domain event emitted by Ambulance & Dispatch Service on exchange "dispatch.events".
 * Always includes patientId (Patient at the center) and eventId for consumer idempotency.
 */
public record DispatchEvent(
        String eventId,
        String eventType,
        Instant occurredAt,
        Long patientId,
        Long dispatchId,
        Long incidentId,
        Long ambulanceId,
        String plateNumber,
        Long hospitalId,
        String hospitalName,
        DispatchStatus status,
        Integer etaMinutes,
        Double ambulanceLatitude,
        Double ambulanceLongitude,
        Double destinationLatitude,
        Double destinationLongitude,
        String reason,
        String message
) {
}
