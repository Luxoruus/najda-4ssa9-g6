package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.PublishStatus;

import java.time.Instant;

public record OutboxEventResponse(
        Long id,
        String eventId,
        String eventType,
        String routingKey,
        Long patientId,
        Long dispatchId,
        Long incidentId,
        PublishStatus publishStatus,
        Instant createdAt,
        String payloadJson
) {
}
