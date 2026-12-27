package com.najda.hospital_service.service;

import com.najda.hospital_service.dto.MedicalRecordTransferRequest;
import com.najda.hospital_service.dto.MedicalRecordTransferResponse;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.entity.MedicalRecordTransfer;
import com.najda.hospital_service.entity.TransferStatus;
import com.najda.hospital_service.event.EhrReceivedEvent;
import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.HospitalRepository;
import com.najda.hospital_service.repository.MedicalRecordTransferRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Logique métier de la réception des transmissions de dossiers médicaux.
 */
@Service
@RequiredArgsConstructor // injection des dépendances par le constructeur
public class MedicalRecordTransferService {

    private final MedicalRecordTransferRepository medicalRecordTransferRepository;
    private final HospitalRepository hospitalRepository;
    private final OutboxService outboxService;

    // Enregistre une transmission (une nouvelle ligne à chaque appel). 404 si l'hôpital n'existe pas.
    @Transactional
    public MedicalRecordTransferResponse receive(Long hospitalId, MedicalRecordTransferRequest request) {
        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hôpital introuvable avec l'id " + hospitalId));

        MedicalRecordTransfer transfer = new MedicalRecordTransfer();
        transfer.setPatientId(request.patientId());
        transfer.setIncidentId(request.incidentId());
        transfer.setHospitalId(hospital.getId());
        transfer.setRecordReference(request.recordReference());
        transfer.setReceivedAt(LocalDateTime.now());
        transfer.setStatus(TransferStatus.RECEIVED);
        MedicalRecordTransfer saved = medicalRecordTransferRepository.save(transfer);

        // Événement EhrReceived écrit dans l'outbox, dans la même transaction que la transmission.
        // receivedAt est converti en UTC, comme occurredAt.
        EhrReceivedEvent event = EhrReceivedEvent.of(hospital.getId(), hospital.getName(),
                saved.getPatientId(), saved.getIncidentId(), saved.getRecordReference(),
                saved.getReceivedAt().atZone(ZoneId.systemDefault()).toInstant(), saved.getStatus());
        outboxService.enqueue(EhrReceivedEvent.ROUTING_KEY, event.eventId(), event);

        return MedicalRecordTransferResponse.fromEntity(saved);
    }
}
