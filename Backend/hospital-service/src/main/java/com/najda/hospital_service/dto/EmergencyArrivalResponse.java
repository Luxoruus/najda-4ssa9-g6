package com.najda.hospital_service.dto;

import com.najda.hospital_service.entity.ArrivalStatus;
import com.najda.hospital_service.entity.EmergencyArrival;

import java.time.LocalDateTime;

/**
 * Arrivée d'urgence renvoyée au client (une ligne du tableau des arrivées).
 */
public record EmergencyArrivalResponse(
        Long id,
        Long hospitalId,
        Long incidentId,
        Long patientId,
        Long dispatchId,
        Long ambulanceId,
        String plateNumber,
        String reason,
        Integer etaMinutes,
        ArrivalStatus status,
        String lastVitalSigns,
        String clinicalSuspicion,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {

    // Conversion entité -> DTO de réponse
    public static EmergencyArrivalResponse fromEntity(EmergencyArrival arrival) {
        return new EmergencyArrivalResponse(
                arrival.getId(),
                arrival.getHospital().getId(),
                arrival.getIncidentId(),
                arrival.getPatientId(),
                arrival.getDispatchId(),
                arrival.getAmbulanceId(),
                arrival.getPlateNumber(),
                arrival.getReason(),
                arrival.getEtaMinutes(),
                arrival.getStatus(),
                arrival.getLastVitalSigns(),
                arrival.getClinicalSuspicion(),
                arrival.getCreatedAt(),
                arrival.getUpdatedAt()
        );
    }
}
