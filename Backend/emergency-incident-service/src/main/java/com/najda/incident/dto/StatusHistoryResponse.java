package com.najda.incident.dto;

import com.najda.incident.entity.IncidentStatusHistory;
import com.najda.incident.entity.enums.IncidentStatus;

import java.time.Instant;

public record StatusHistoryResponse(IncidentStatus fromStatus, IncidentStatus toStatus, String reason,
                                    String changedBy, Instant changedAt) {

    public static StatusHistoryResponse from(IncidentStatusHistory h) {
        return new StatusHistoryResponse(h.getFromStatus(), h.getToStatus(), h.getReason(),
                h.getChangedBy(), h.getChangedAt());
    }
}
