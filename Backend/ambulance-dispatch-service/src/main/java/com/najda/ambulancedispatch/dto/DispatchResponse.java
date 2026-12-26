package com.najda.ambulancedispatch.dto;

import com.najda.ambulancedispatch.entity.*;

import java.time.Instant;
import java.util.List;

public record DispatchResponse(
        Long id,
        Long patientId,
        Long incidentId,
        DispatchStatus status,
        SeverityLevel severity,
        AmbulanceType requiredType,
        String requiredSpecialty,
        Double pickupLat,
        Double pickupLng,
        PatientSummary patient,
        AmbulanceSummary ambulance,
        HospitalSummary hospital,
        Double distanceToPatientKm,
        Integer etaToPatientMinutes,
        Double distanceToHospitalKm,
        Integer etaToHospitalMinutes,
        Instant assignedAt,
        Instant enRouteAt,
        Instant onSiteAt,
        Instant transportingAt,
        Instant atHospitalAt,
        Instant completedAt,
        Instant cancelledAt,
        String cancelReason,
        List<RouteResponse> routes
) {
    public record PatientSummary(
            Long id,
            String fullName,
            String phone,
            String address,
            String medicalNotes
    ) {}

    public record AmbulanceSummary(
            Long id,
            String plateNumber,
            AmbulanceType type,
            AmbulanceStatus status,
            Double latitude,
            Double longitude
    ) {}

    public record HospitalSummary(
            Long id,
            String name,
            Double latitude,
            Double longitude
    ) {}
}
