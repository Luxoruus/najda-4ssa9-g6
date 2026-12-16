package com.najda.hospital_service.service;

import com.najda.hospital_service.dto.ArrivalStatusRequest;
import com.najda.hospital_service.dto.EmergencyArrivalResponse;
import com.najda.hospital_service.entity.ArrivalStatus;
import com.najda.hospital_service.entity.EmergencyArrival;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.exception.BadRequestException;
import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de EmergencyArrivalService : les repositories sont simulés avec Mockito
 * (aucune base de données, aucun contexte Spring).
 */
@ExtendWith(MockitoExtension.class)
class EmergencyArrivalServiceTest {

    @Mock
    private EmergencyArrivalRepository emergencyArrivalRepository;

    @Mock
    private HospitalRepository hospitalRepository;

    @InjectMocks
    private EmergencyArrivalService emergencyArrivalService;

    private final Hospital hospital =
            new Hospital(1L, "CHU Charles Nicolle", "Tunis", "000", 36.7986, 10.1583, true);

    // Date de référence pour construire des createdAt différents
    private final LocalDateTime base = LocalDateTime.of(2026, 1, 1, 10, 0);

    // Fabrique une arrivée de test pour l'hôpital 1
    private EmergencyArrival arrival(Long id, Long incidentId, Integer eta, ArrivalStatus status,
                                     LocalDateTime createdAt) {
        EmergencyArrival arrival = new EmergencyArrival();
        arrival.setId(id);
        arrival.setHospital(hospital);
        arrival.setIncidentId(incidentId);
        arrival.setPatientId(id);
        arrival.setReason("Motif " + id);
        arrival.setEtaMinutes(eta);
        arrival.setStatus(status);
        arrival.setCreatedAt(createdAt);
        arrival.setUpdatedAt(createdAt);
        return arrival;
    }

    @Test
    @DisplayName("GET : tri par ETA croissante, ETA null en dernier, puis par createdAt")
    void findByHospital_triParEta() {
        when(hospitalRepository.existsById(1L)).thenReturn(true);
        // Ordre volontairement mélangé en sortie du repository
        when(emergencyArrivalRepository.findByHospitalId(1L)).thenReturn(List.of(
                arrival(1L, 101L, 15, ArrivalStatus.EN_ROUTE, base),
                arrival(2L, 102L, null, ArrivalStatus.ANNOUNCED, base),
                arrival(3L, 103L, 5, ArrivalStatus.ANNOUNCED, base.plusMinutes(2)),
                arrival(4L, 104L, 5, ArrivalStatus.EN_ROUTE, base.plusMinutes(1))
        ));

        List<EmergencyArrivalResponse> result = emergencyArrivalService.findByHospital(1L, null);

        // ETA 5 (créée en premier), ETA 5 (créée ensuite), ETA 15, puis sans ETA
        assertThat(result).extracting(EmergencyArrivalResponse::incidentId)
                .containsExactly(104L, 103L, 101L, 102L);
        assertThat(result.get(3).etaMinutes()).isNull();
    }

    @Test
    @DisplayName("GET : filtre status en minuscules accepté")
    void findByHospital_filtreMinuscules() {
        when(hospitalRepository.existsById(1L)).thenReturn(true);
        when(emergencyArrivalRepository.findByHospitalIdAndStatus(1L, ArrivalStatus.EN_ROUTE))
                .thenReturn(List.of(arrival(2L, 102L, 15, ArrivalStatus.EN_ROUTE, base)));

        List<EmergencyArrivalResponse> result = emergencyArrivalService.findByHospital(1L, "en_route");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).status()).isEqualTo(ArrivalStatus.EN_ROUTE);
        // Avec un filtre, la liste complète n'est pas demandée
        verify(emergencyArrivalRepository, never()).findByHospitalId(anyLong());
    }

    @Test
    @DisplayName("GET : filtre status inconnu -> 400 avec la liste des valeurs autorisées")
    void findByHospital_filtreInconnu_400() {
        assertThatThrownBy(() -> emergencyArrivalService.findByHospital(1L, "XYZ"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("XYZ")
                .hasMessageContaining("ANNOUNCED")
                .hasMessageContaining("EN_ROUTE")
                .hasMessageContaining("ARRIVED")
                .hasMessageContaining("CANCELLED");
        // Le filtre est vérifié avant tout accès aux données
        verifyNoInteractions(hospitalRepository, emergencyArrivalRepository);
    }

    @Test
    @DisplayName("GET : 404 si l'hôpital n'existe pas")
    void findByHospital_hopitalInconnu_404() {
        when(hospitalRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> emergencyArrivalService.findByHospital(99L, null))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
        verifyNoInteractions(emergencyArrivalRepository);
    }

    @Test
    @DisplayName("PATCH : 404 si l'hôpital n'existe pas")
    void updateStatus_hopitalInconnu_404() {
        when(hospitalRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> emergencyArrivalService.updateStatus(99L, 1L, new ArrivalStatusRequest("ARRIVED")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Hôpital");
        verify(emergencyArrivalRepository, never()).save(any());
    }

    @Test
    @DisplayName("PATCH : statut valide (minuscules acceptées) -> statut et updatedAt mis à jour")
    void updateStatus_ok() {
        EmergencyArrival existante = arrival(1L, 101L, 8, ArrivalStatus.ANNOUNCED, base);
        when(hospitalRepository.existsById(1L)).thenReturn(true);
        when(emergencyArrivalRepository.findByIdAndHospitalId(1L, 1L)).thenReturn(Optional.of(existante));
        when(emergencyArrivalRepository.save(any(EmergencyArrival.class))).thenAnswer(inv -> inv.getArgument(0));

        EmergencyArrivalResponse response =
                emergencyArrivalService.updateStatus(1L, 1L, new ArrivalStatusRequest("en_route"));

        assertThat(response.status()).isEqualTo(ArrivalStatus.EN_ROUTE);
        assertThat(response.updatedAt()).isAfter(base);
        assertThat(response.createdAt()).isEqualTo(base);   // createdAt inchangé
        verify(emergencyArrivalRepository).save(existante);
    }

    @Test
    @DisplayName("PATCH : statut inconnu -> 400 avec la liste des valeurs autorisées")
    void updateStatus_statutInconnu_400() {
        assertThatThrownBy(() -> emergencyArrivalService.updateStatus(1L, 1L, new ArrivalStatusRequest("BIDON")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("BIDON")
                .hasMessageContaining("ANNOUNCED");
        verifyNoInteractions(hospitalRepository, emergencyArrivalRepository);
    }

    @Test
    @DisplayName("PATCH : 404 si l'arrivée n'existe pas")
    void updateStatus_arriveeAbsente_404() {
        when(hospitalRepository.existsById(1L)).thenReturn(true);
        when(emergencyArrivalRepository.findByIdAndHospitalId(999L, 1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> emergencyArrivalService.updateStatus(1L, 999L, new ArrivalStatusRequest("ARRIVED")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("999");
        verify(emergencyArrivalRepository, never()).save(any());
    }

    @Test
    @DisplayName("PATCH : 404 si l'arrivée appartient à un autre hôpital")
    void updateStatus_arriveeDUnAutreHopital_404() {
        when(hospitalRepository.existsById(2L)).thenReturn(true);
        // L'arrivée 1 existe, mais pour l'hôpital 1 : la recherche filtrée sur l'hôpital 2 ne la trouve pas
        when(emergencyArrivalRepository.findByIdAndHospitalId(1L, 2L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> emergencyArrivalService.updateStatus(2L, 1L, new ArrivalStatusRequest("ARRIVED")))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("hôpital 2");
        verify(emergencyArrivalRepository, never()).save(any());
    }
}
