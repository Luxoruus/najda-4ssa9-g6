package com.najda.hospital_service.dto;

import com.najda.hospital_service.entity.MedicalRecordTransfer;
import com.najda.hospital_service.entity.TransferStatus;

import java.time.LocalDateTime;

/**
 * Transmission de dossier médical renvoyée au client.
 */
public record MedicalRecordTransferResponse(
        Long id,
        Long patientId,
        Long incidentId,
        Long hospitalId,
        String recordReference,
        LocalDateTime receivedAt,
        TransferStatus status
) {

    // Conversion entité -> DTO de réponse
    public static MedicalRecordTransferResponse fromEntity(MedicalRecordTransfer transfer) {
        return new MedicalRecordTransferResponse(
                transfer.getId(),
                transfer.getPatientId(),
                transfer.getIncidentId(),
                transfer.getHospitalId(),
                transfer.getRecordReference(),
                transfer.getReceivedAt(),
                transfer.getStatus()
        );
    }
}
