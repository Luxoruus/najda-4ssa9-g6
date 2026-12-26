package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.DispatchStatus;

import java.util.Map;

public record DispatchStatsResponse(
        long totalAmbulances,
        long availableAmbulances,
        long busyAmbulances,
        long offlineAmbulances,
        long totalDispatches,
        long activeDispatches,
        long completedDispatches,
        long cancelledDispatches,
        double averageEtaToPatientMinutes,
        double averageMissionDurationMinutes,
        Map<DispatchStatus, Long> dispatchesByStatus
) {
}
