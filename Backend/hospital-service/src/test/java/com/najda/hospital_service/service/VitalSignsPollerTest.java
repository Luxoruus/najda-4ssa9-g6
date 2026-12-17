package com.najda.hospital_service.service;

import com.najda.hospital_service.client.HealthMonitoringClient;
import com.najda.hospital_service.dto.MeasurementResponse;
import com.najda.hospital_service.entity.ArrivalStatus;
import com.najda.hospital_service.entity.EmergencyArrival;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import feign.FeignException;
import feign.Request;
import feign.RetryableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de la lecture des signes vitaux : repository et client Feign simulés avec Mockito
 * (aucune base de données, aucun appel réseau, aucun contexte Spring).
 */
@ExtendWith(MockitoExtension.class)
class VitalSignsPollerTest {

    private static final String OLD_VALUE = "Pouls 80, SpO2 97 %";

    @Mock
    private EmergencyArrivalRepository emergencyArrivalRepository;

    @Mock
    private HealthMonitoringClient healthMonitoringClient;

    @InjectMocks
    private VitalSignsPoller poller;

    // Contenu simulé de la table
    private final List<EmergencyArrival> table = new ArrayList<>();

    // Le repository simulé filtre et met à jour la liste comme le feraient les requêtes SQL
    @BeforeEach
    void simulerRepository() {
        lenient().when(emergencyArrivalRepository.findByStatusIn(anyCollection())).thenAnswer(call -> {
            Collection<ArrivalStatus> statuses = call.getArgument(0);
            return table.stream().filter(a -> statuses.contains(a.getStatus())).toList();
        });
        lenient().when(emergencyArrivalRepository.updateVitalSigns(
                anyLong(), anyString(), any(LocalDateTime.class), anyCollection())).thenAnswer(call -> {
            Long id = call.getArgument(0);
            Collection<ArrivalStatus> statuses = call.getArgument(3);
            List<EmergencyArrival> found = table.stream()
                    .filter(a -> a.getId().equals(id) && statuses.contains(a.getStatus())).toList();
            found.forEach(a -> a.setLastVitalSigns(call.getArgument(1)));
            return found.size();
        });
    }

    private EmergencyArrival arrival(Long id, Long patientId, ArrivalStatus status) {
        EmergencyArrival arrival = new EmergencyArrival();
        arrival.setId(id);
        arrival.setPatientId(patientId);
        arrival.setStatus(status);
        arrival.setLastVitalSigns(OLD_VALUE);
        arrival.setClinicalSuspicion("Suspicion d'infarctus");
        table.add(arrival);
        return arrival;
    }

    private MeasurementResponse measurement(Long patientId, Integer heartRate, Integer spo2) {
        return new MeasurementResponse(patientId, heartRate, spo2, Instant.now());
    }

    private Request request() {
        return Request.create(Request.HttpMethod.GET, "/api/v1/measurements/latest",
                Map.of(), null, StandardCharsets.UTF_8, null);
    }

    private void verifierAucuneMiseAJour() {
        verify(emergencyArrivalRepository, never()).updateVitalSigns(any(), any(), any(), any());
    }

    @Test
    @DisplayName("Mesure reçue : lastVitalSigns mis à jour (ANNOUNCED et EN_ROUTE), clinicalSuspicion inchangé")
    void mesureRecue_signesVitauxMisAJour() {
        EmergencyArrival annoncee = arrival(1L, 10L, ArrivalStatus.ANNOUNCED);
        EmergencyArrival enRoute = arrival(2L, 20L, ArrivalStatus.EN_ROUTE);
        when(healthMonitoringClient.latest(10L)).thenReturn(measurement(10L, 128, 89));
        when(healthMonitoringClient.latest(20L)).thenReturn(measurement(20L, 75, 98));

        poller.refreshVitalSigns();

        assertThat(annoncee.getLastVitalSigns()).isEqualTo("Pouls 128, SpO2 89 %");
        assertThat(enRoute.getLastVitalSigns()).isEqualTo("Pouls 75, SpO2 98 %");
        assertThat(annoncee.getClinicalSuspicion()).isEqualTo("Suspicion d'infarctus");
        // Jamais de save() complet : il pourrait écraser un statut modifié entre-temps
        verify(emergencyArrivalRepository, never()).save(any());
    }

    @Test
    @DisplayName("404 (aucune mesure) : valeur inchangée, aucune exception")
    void aucuneMesure_valeurInchangee() {
        EmergencyArrival arrival = arrival(1L, 10L, ArrivalStatus.EN_ROUTE);
        when(healthMonitoringClient.latest(10L))
                .thenThrow(new FeignException.NotFound("Not Found", request(), null, null));

        assertThatCode(() -> poller.refreshVitalSigns()).doesNotThrowAnyException();

        assertThat(arrival.getLastVitalSigns()).isEqualTo(OLD_VALUE);
        verifierAucuneMiseAJour();
    }

    @Test
    @DisplayName("Service indisponible ou timeout : aucune exception, les autres arrivées sont traitées")
    void serviceIndisponible_autresArriveesTraitees() {
        EmergencyArrival indisponible = arrival(1L, 10L, ArrivalStatus.EN_ROUTE);
        EmergencyArrival timeout = arrival(2L, 20L, ArrivalStatus.EN_ROUTE);
        EmergencyArrival suivante = arrival(3L, 30L, ArrivalStatus.ANNOUNCED);
        when(healthMonitoringClient.latest(10L))
                .thenThrow(new FeignException.ServiceUnavailable("Service Unavailable", request(), null, null));
        when(healthMonitoringClient.latest(20L)).thenThrow(new RetryableException(-1, "Read timed out",
                Request.HttpMethod.GET, new SocketTimeoutException("Read timed out"), (Long) null, request()));
        when(healthMonitoringClient.latest(30L)).thenReturn(measurement(30L, 128, 89));

        assertThatCode(() -> poller.refreshVitalSigns()).doesNotThrowAnyException();

        assertThat(indisponible.getLastVitalSigns()).isEqualTo(OLD_VALUE);
        assertThat(timeout.getLastVitalSigns()).isEqualTo(OLD_VALUE);
        assertThat(suivante.getLastVitalSigns()).isEqualTo("Pouls 128, SpO2 89 %");
    }

    @Test
    @DisplayName("Arrivées ARRIVED et CANCELLED : aucun appel à Health Monitoring")
    void etatsFinaux_aucunAppel() {
        arrival(1L, 10L, ArrivalStatus.ARRIVED);
        arrival(2L, 20L, ArrivalStatus.CANCELLED);

        poller.refreshVitalSigns();

        verifyNoInteractions(healthMonitoringClient);
        verifierAucuneMiseAJour();
    }

    @Test
    @DisplayName("Mesure sans pouls ou sans SpO2 : valeur inchangée")
    void mesureIncomplete_valeurInchangee() {
        arrival(1L, 10L, ArrivalStatus.EN_ROUTE);
        arrival(2L, 20L, ArrivalStatus.EN_ROUTE);
        when(healthMonitoringClient.latest(10L)).thenReturn(measurement(10L, null, 89));
        when(healthMonitoringClient.latest(20L)).thenReturn(measurement(20L, 128, null));

        poller.refreshVitalSigns();

        verifierAucuneMiseAJour();
    }

    @Test
    @DisplayName("Base indisponible : aucune exception, aucun appel à Health Monitoring")
    void erreurBase_aucuneException() {
        when(emergencyArrivalRepository.findByStatusIn(anyCollection()))
                .thenThrow(new RuntimeException("Base indisponible"));

        assertThatCode(() -> poller.refreshVitalSigns()).doesNotThrowAnyException();

        verifyNoInteractions(healthMonitoringClient);
    }
}
