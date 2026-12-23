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
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.ZoneId;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de MedicalRecordTransferService : les repositories et l'outbox sont simulés
 * avec Mockito (aucune base de données, aucun contexte Spring).
 */
@ExtendWith(MockitoExtension.class)
class MedicalRecordTransferServiceTest {

    @Mock
    private MedicalRecordTransferRepository medicalRecordTransferRepository;

    @Mock
    private HospitalRepository hospitalRepository;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private MedicalRecordTransferService medicalRecordTransferService;

    private final Hospital hospital =
            new Hospital(1L, "CHU Charles Nicolle", "Tunis", "000", 36.7986, 10.1583, true);
    private final MedicalRecordTransferRequest request =
            new MedicalRecordTransferRequest(5L, 201L, "EHR-2026-0005");

    @Test
    @DisplayName("POST : transmission enregistrée en RECEIVED et événement EhrReceived écrit dans l'outbox")
    void receive_ok() {
        when(hospitalRepository.findById(1L)).thenReturn(Optional.of(hospital));
        // Simule l'id généré par la base
        when(medicalRecordTransferRepository.save(any(MedicalRecordTransfer.class))).thenAnswer(inv -> {
            MedicalRecordTransfer transfer = inv.getArgument(0);
            transfer.setId(42L);
            return transfer;
        });

        MedicalRecordTransferResponse response = medicalRecordTransferService.receive(1L, request);

        assertThat(response.id()).isEqualTo(42L);
        assertThat(response.patientId()).isEqualTo(5L);
        assertThat(response.incidentId()).isEqualTo(201L);
        assertThat(response.hospitalId()).isEqualTo(1L);
        assertThat(response.recordReference()).isEqualTo("EHR-2026-0005");
        assertThat(response.receivedAt()).isNotNull();
        assertThat(response.status()).isEqualTo(TransferStatus.RECEIVED);

        ArgumentCaptor<EhrReceivedEvent> captor = ArgumentCaptor.forClass(EhrReceivedEvent.class);
        ArgumentCaptor<String> eventId = ArgumentCaptor.forClass(String.class);
        verify(outboxService).enqueue(eq("hospital.ehr.received"), eventId.capture(), captor.capture());
        EhrReceivedEvent event = captor.getValue();
        assertThat(event.eventId()).isNotBlank().isEqualTo(eventId.getValue());
        assertThat(event.eventType()).isEqualTo("EhrReceived");
        assertThat(event.occurredAt()).isNotNull();
        assertThat(event.hospitalId()).isEqualTo(1L);
        assertThat(event.hospitalName()).isEqualTo("CHU Charles Nicolle");
        assertThat(event.patientId()).isEqualTo(5L);
        assertThat(event.incidentId()).isEqualTo(201L);
        assertThat(event.recordReference()).isEqualTo("EHR-2026-0005");
        // Même instant que la transmission enregistrée
        assertThat(event.receivedAt())
                .isEqualTo(response.receivedAt().atZone(ZoneId.systemDefault()).toInstant());
        assertThat(event.status()).isEqualTo(TransferStatus.RECEIVED);
    }

    @Test
    @DisplayName("POST : 404 si l'hôpital n'existe pas, sans transmission ni événement")
    void receive_hopitalInconnu_404() {
        when(hospitalRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> medicalRecordTransferService.receive(99L, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
        verifyNoInteractions(medicalRecordTransferRepository, outboxService);
    }
}
