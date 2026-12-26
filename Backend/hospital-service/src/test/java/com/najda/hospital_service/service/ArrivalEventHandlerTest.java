package com.najda.hospital_service.service;

import com.najda.hospital_service.entity.ArrivalStatus;
import com.najda.hospital_service.entity.EmergencyArrival;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.event.ArrivalReceivedEvent;
import com.najda.hospital_service.event.DispatchEvent;
import com.najda.hospital_service.event.EtaUpdatedEvent;
import com.najda.hospital_service.event.IncidentEvent;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de ArrivalEventHandler : repositories et idempotence simulés avec Mockito
 * (aucune base de données, aucun RabbitMQ, aucun contexte Spring).
 */
@ExtendWith(MockitoExtension.class)
class ArrivalEventHandlerTest {

    @Mock
    private EmergencyArrivalRepository emergencyArrivalRepository;

    @Mock
    private HospitalRepository hospitalRepository;

    @Mock
    private ProcessedEventService processedEventService;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private ArrivalEventHandler handler;

    private final Hospital hospital =
            new Hospital(1L, "CHU Charles Nicolle", "Tunis", "000", 36.7986, 10.1583, true);

    // Date ancienne, pour vérifier que updatedAt change
    private final LocalDateTime oldDate = LocalDateTime.of(2026, 1, 1, 10, 0);

    // --- Fabriques de données de test ---

    private DispatchEvent dispatch(String eventId, String type, Long hospitalId, String ambulanceId,
                                   String plate, Integer eta) {
        return new DispatchEvent(eventId, type, 5L, 900L, 101L, ambulanceId, plate,
                hospitalId, eta, Instant.now());
    }

    private EmergencyArrival arrival(Long id, ArrivalStatus status, Integer eta) {
        EmergencyArrival arrival = new EmergencyArrival();
        arrival.setId(id);
        arrival.setHospital(hospital);
        arrival.setIncidentId(101L);
        arrival.setPatientId(5L);
        arrival.setReason("Chute détectée");
        arrival.setStatus(status);
        arrival.setEtaMinutes(eta);
        arrival.setCreatedAt(oldDate);
        arrival.setUpdatedAt(oldDate);
        return arrival;
    }

    // L'événement n'a encore jamais été traité
    private void nouvelEvenement(String eventId) {
        when(processedEventService.markProcessed(eventId)).thenReturn(true);
    }

    // L'hôpital 1 existe et l'arrivée (1, 101) est celle fournie (ou absente)
    private void arriveeExistante(EmergencyArrival arrival) {
        when(hospitalRepository.existsById(1L)).thenReturn(true);
        when(emergencyArrivalRepository.findByHospitalIdAndIncidentId(1L, 101L))
                .thenReturn(Optional.ofNullable(arrival));
    }

    // --- AmbulanceAssigned ---

    @Test
    @DisplayName("AmbulanceAssigned : crée l'arrivée en ANNOUNCED avec les infos du dispatch")
    void ambulanceAssigned_creation() {
        nouvelEvenement("e1");
        arriveeExistante(null);
        when(hospitalRepository.getReferenceById(1L)).thenReturn(hospital);

        handler.handle(dispatch("e1", "AmbulanceAssigned", 1L, "7", "123 TUN 4567", 12));

        ArgumentCaptor<EmergencyArrival> saved = ArgumentCaptor.forClass(EmergencyArrival.class);
        verify(emergencyArrivalRepository).save(saved.capture());
        EmergencyArrival created = saved.getValue();
        assertThat(created.getHospital()).isSameAs(hospital);
        assertThat(created.getIncidentId()).isEqualTo(101L);
        assertThat(created.getPatientId()).isEqualTo(5L);
        assertThat(created.getDispatchId()).isEqualTo(900L);
        assertThat(created.getAmbulanceId()).isEqualTo(7L);
        assertThat(created.getPlateNumber()).isEqualTo("123 TUN 4567");
        assertThat(created.getEtaMinutes()).isEqualTo(12);
        assertThat(created.getStatus()).isEqualTo(ArrivalStatus.ANNOUNCED);
        assertThat(created.getReason()).isEqualTo("Non précisé");
        assertThat(created.getUpdatedAt()).isNotNull();

        // Une ligne outbox hospital.arrival.received avec les bons champs
        ArgumentCaptor<String> eventId = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueue(eq("hospital.arrival.received"), eventId.capture(), payload.capture());
        ArrivalReceivedEvent event = (ArrivalReceivedEvent) payload.getValue();
        assertThat(event.eventId()).isEqualTo(eventId.getValue()).isNotBlank();
        assertThat(event.eventType()).isEqualTo("ArrivalReceived");
        assertThat(event.occurredAt()).isNotNull();
        assertThat(event.hospitalId()).isEqualTo(1L);
        assertThat(event.hospitalName()).isEqualTo("CHU Charles Nicolle");
        assertThat(event.incidentId()).isEqualTo(101L);
        assertThat(event.patientId()).isEqualTo(5L);
        assertThat(event.dispatchId()).isEqualTo(900L);
        assertThat(event.ambulanceId()).isEqualTo("7");
        assertThat(event.plateNumber()).isEqualTo("123 TUN 4567");
        assertThat(event.etaMinutes()).isEqualTo(12);
        assertThat(event.status()).isEqualTo(ArrivalStatus.ANNOUNCED);
    }

    @Test
    @DisplayName("AmbulanceAssigned : réaffectation = mise à jour de la même ligne, sans doublon ni changement de statut")
    void ambulanceAssigned_reaffectation() {
        EmergencyArrival existante = arrival(1L, ArrivalStatus.EN_ROUTE, 10);
        nouvelEvenement("e2");
        arriveeExistante(existante);

        handler.handle(dispatch("e2", "AmbulanceAssigned", 1L, "8", "999 TUN 1111", 6));

        // Une seule sauvegarde, sur l'objet existant : pas de nouvelle ligne
        verify(emergencyArrivalRepository, times(1)).save(existante);
        verify(hospitalRepository, never()).getReferenceById(anyLong());
        assertThat(existante.getAmbulanceId()).isEqualTo(8L);
        assertThat(existante.getPlateNumber()).isEqualTo("999 TUN 1111");
        assertThat(existante.getEtaMinutes()).isEqualTo(6);
        assertThat(existante.getStatus()).isEqualTo(ArrivalStatus.EN_ROUTE);   // statut inchangé
        assertThat(existante.getReason()).isEqualTo("Chute détectée");          // motif conservé
        assertThat(existante.getUpdatedAt()).isAfter(oldDate);
        // Simple mise à jour : aucun ArrivalReceived
        verifyNoInteractions(outboxService);
    }

    @Test
    @DisplayName("AmbulanceAssigned : hôpital inconnu -> ignoré")
    void ambulanceAssigned_hopitalInconnu() {
        nouvelEvenement("e3");
        when(hospitalRepository.existsById(42L)).thenReturn(false);

        handler.handle(dispatch("e3", "AmbulanceAssigned", 42L, "7", null, 5));

        verifyNoInteractions(emergencyArrivalRepository);
    }

    @Test
    @DisplayName("AmbulanceAssigned : hospitalId manquant -> ignoré")
    void ambulanceAssigned_sansHopital() {
        nouvelEvenement("e4");

        handler.handle(dispatch("e4", "AmbulanceAssigned", null, "7", null, 5));

        verifyNoInteractions(emergencyArrivalRepository, hospitalRepository);
    }

    // --- PatientTransportStarted, PatientDelivered, DispatchCancelled ---

    @Test
    @DisplayName("PatientTransportStarted : passage en EN_ROUTE")
    void transportStarted_enRoute() {
        EmergencyArrival existante = arrival(1L, ArrivalStatus.ANNOUNCED, 8);
        nouvelEvenement("e5");
        arriveeExistante(existante);

        handler.handle(dispatch("e5", "PatientTransportStarted", 1L, null, null, null));

        verify(emergencyArrivalRepository).save(existante);
        assertThat(existante.getStatus()).isEqualTo(ArrivalStatus.EN_ROUTE);
        assertThat(existante.getEtaMinutes()).isEqualTo(8);   // pas d'ETA dans l'événement : conservée
        assertThat(existante.getUpdatedAt()).isAfter(oldDate);
        verifyNoInteractions(outboxService);
    }

    @Test
    @DisplayName("PatientTransportStarted : crée l'arrivée en EN_ROUTE si elle manque")
    void transportStarted_creation() {
        nouvelEvenement("e6");
        arriveeExistante(null);
        when(hospitalRepository.getReferenceById(1L)).thenReturn(hospital);

        handler.handle(dispatch("e6", "PatientTransportStarted", 1L, "7", null, 9));

        ArgumentCaptor<EmergencyArrival> saved = ArgumentCaptor.forClass(EmergencyArrival.class);
        verify(emergencyArrivalRepository).save(saved.capture());
        assertThat(saved.getValue().getStatus()).isEqualTo(ArrivalStatus.EN_ROUTE);
        assertThat(saved.getValue().getEtaMinutes()).isEqualTo(9);

        // Création par PatientTransportStarted : ArrivalReceived avec le statut EN_ROUTE
        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueue(eq("hospital.arrival.received"), any(), payload.capture());
        assertThat(((ArrivalReceivedEvent) payload.getValue()).status()).isEqualTo(ArrivalStatus.EN_ROUTE);
    }

    @Test
    @DisplayName("PatientDelivered : passage en ARRIVED avec ETA 0")
    void patientDelivered_arrived() {
        EmergencyArrival existante = arrival(1L, ArrivalStatus.EN_ROUTE, 6);
        nouvelEvenement("e7");
        arriveeExistante(existante);

        handler.handle(dispatch("e7", "PatientDelivered", 1L, null, null, null));

        verify(emergencyArrivalRepository).save(existante);
        assertThat(existante.getStatus()).isEqualTo(ArrivalStatus.ARRIVED);
        assertThat(existante.getEtaMinutes()).isZero();
        verifyNoInteractions(outboxService);
    }

    @Test
    @DisplayName("DispatchCancelled : passage en CANCELLED")
    void dispatchCancelled() {
        EmergencyArrival existante = arrival(1L, ArrivalStatus.ANNOUNCED, 8);
        nouvelEvenement("e8");
        arriveeExistante(existante);

        handler.handle(dispatch("e8", "DispatchCancelled", 1L, null, null, null));

        verify(emergencyArrivalRepository).save(existante);
        assertThat(existante.getStatus()).isEqualTo(ArrivalStatus.CANCELLED);
    }

    // --- IncidentCancelled ---

    @Test
    @DisplayName("IncidentCancelled : annule les arrivées non finales de l'incident, pas les finales")
    void incidentCancelled() {
        EmergencyArrival enRoute = arrival(1L, ArrivalStatus.EN_ROUTE, 6);
        EmergencyArrival arrivee = arrival(2L, ArrivalStatus.ARRIVED, 0);
        nouvelEvenement("e9");
        when(emergencyArrivalRepository.findByIncidentId(101L)).thenReturn(List.of(enRoute, arrivee));

        handler.handle(new IncidentEvent("e9", "IncidentCancelled", 101L, Instant.now()));

        assertThat(enRoute.getStatus()).isEqualTo(ArrivalStatus.CANCELLED);
        assertThat(arrivee.getStatus()).isEqualTo(ArrivalStatus.ARRIVED);
        verify(emergencyArrivalRepository).save(enRoute);
        verify(emergencyArrivalRepository, never()).save(arrivee);
    }

    // --- IncidentClosed ---

    @Test
    @DisplayName("IncidentClosed : ANNOUNCED et EN_ROUTE passent en CANCELLED, ARRIVED et CANCELLED inchangées")
    void incidentClosed_annuleLesNonFinales() {
        EmergencyArrival annoncee = arrival(1L, ArrivalStatus.ANNOUNCED, 8);
        EmergencyArrival enRoute = arrival(2L, ArrivalStatus.EN_ROUTE, 4);
        EmergencyArrival arrivee = arrival(3L, ArrivalStatus.ARRIVED, 0);
        EmergencyArrival annulee = arrival(4L, ArrivalStatus.CANCELLED, 6);
        nouvelEvenement("e17");
        when(emergencyArrivalRepository.findByIncidentId(101L))
                .thenReturn(List.of(annoncee, enRoute, arrivee, annulee));

        handler.handle(new IncidentEvent("e17", "IncidentClosed", 101L, Instant.now()));

        // Non finales : annulées et datées
        assertThat(annoncee.getStatus()).isEqualTo(ArrivalStatus.CANCELLED);
        assertThat(enRoute.getStatus()).isEqualTo(ArrivalStatus.CANCELLED);
        assertThat(annoncee.getUpdatedAt()).isAfter(oldDate);
        assertThat(enRoute.getUpdatedAt()).isAfter(oldDate);
        verify(emergencyArrivalRepository).save(annoncee);
        verify(emergencyArrivalRepository).save(enRoute);

        // Finales : aucun changement, aucune sauvegarde
        assertThat(arrivee.getStatus()).isEqualTo(ArrivalStatus.ARRIVED);
        assertThat(annulee.getStatus()).isEqualTo(ArrivalStatus.CANCELLED);
        assertThat(arrivee.getUpdatedAt()).isEqualTo(oldDate);
        assertThat(annulee.getUpdatedAt()).isEqualTo(oldDate);
        verify(emergencyArrivalRepository, never()).save(arrivee);
        verify(emergencyArrivalRepository, never()).save(annulee);
    }

    @Test
    @DisplayName("IncidentClosed : aucune arrivée pour l'incident -> rien n'est enregistré")
    void incidentClosed_aucuneArrivee() {
        nouvelEvenement("e18");
        when(emergencyArrivalRepository.findByIncidentId(555L)).thenReturn(List.of());

        handler.handle(new IncidentEvent("e18", "IncidentClosed", 555L, Instant.now()));

        verify(emergencyArrivalRepository, never()).save(any());
    }

    @Test
    @DisplayName("IncidentClosed : incidentId manquant -> ignoré")
    void incidentClosed_sansIncident() {
        nouvelEvenement("e19");

        handler.handle(new IncidentEvent("e19", "IncidentClosed", null, Instant.now()));

        verifyNoInteractions(emergencyArrivalRepository);
    }

    @Test
    @DisplayName("IncidentClosed en double (même eventId) : ignoré")
    void incidentClosed_doublon() {
        when(processedEventService.markProcessed("e20")).thenReturn(false);

        handler.handle(new IncidentEvent("e20", "IncidentClosed", 101L, Instant.now()));

        verifyNoInteractions(emergencyArrivalRepository);
    }

    // --- EtaUpdated ---

    @Test
    @DisplayName("EtaUpdated : secondes converties en minutes (arrondi supérieur) pour une arrivée EN_ROUTE")
    void etaUpdated_enRoute() {
        EmergencyArrival existante = arrival(1L, ArrivalStatus.EN_ROUTE, 10);
        nouvelEvenement("e10");
        when(emergencyArrivalRepository.findByHospitalIdAndIncidentId(1L, 101L))
                .thenReturn(Optional.of(existante));

        handler.handle(new EtaUpdatedEvent("e10", "EtaUpdated", 101L, 1L, 241, Instant.now()));

        verify(emergencyArrivalRepository).save(existante);
        assertThat(existante.getEtaMinutes()).isEqualTo(5);   // 241 s -> 5 min
        assertThat(existante.getUpdatedAt()).isAfter(oldDate);
        verifyNoInteractions(outboxService);
    }

    @Test
    @DisplayName("EtaUpdated : ignoré si l'arrivée n'est pas EN_ROUTE")
    void etaUpdated_horsEnRoute() {
        EmergencyArrival annoncee = arrival(1L, ArrivalStatus.ANNOUNCED, 10);
        nouvelEvenement("e11");
        when(emergencyArrivalRepository.findByIncidentId(101L)).thenReturn(List.of(annoncee));

        // Sans hospitalId : recherche par incident
        handler.handle(new EtaUpdatedEvent("e11", "EtaUpdated", 101L, null, 120, Instant.now()));

        verify(emergencyArrivalRepository, never()).save(any());
        assertThat(annoncee.getEtaMinutes()).isEqualTo(10);
    }

    @Test
    @DisplayName("Conversion secondes -> minutes arrondie à la minute supérieure")
    void conversionSecondesMinutes() {
        assertThat(ArrivalEventHandler.secondsToMinutesRoundedUp(0)).isZero();
        assertThat(ArrivalEventHandler.secondsToMinutesRoundedUp(1)).isEqualTo(1);
        assertThat(ArrivalEventHandler.secondsToMinutesRoundedUp(60)).isEqualTo(1);
        assertThat(ArrivalEventHandler.secondsToMinutesRoundedUp(61)).isEqualTo(2);
        assertThat(ArrivalEventHandler.secondsToMinutesRoundedUp(-30)).isZero();
    }

    // --- Règles communes ---

    @Test
    @DisplayName("Événement en retard : un statut final (ARRIVED) n'est pas modifié")
    void evenementEnRetard_statutFinalInchange() {
        EmergencyArrival arrivee = arrival(1L, ArrivalStatus.ARRIVED, 0);
        nouvelEvenement("e12");
        arriveeExistante(arrivee);

        handler.handle(dispatch("e12", "PatientTransportStarted", 1L, "7", null, 4));

        verify(emergencyArrivalRepository, never()).save(any());
        assertThat(arrivee.getStatus()).isEqualTo(ArrivalStatus.ARRIVED);
        assertThat(arrivee.getEtaMinutes()).isZero();
        assertThat(arrivee.getUpdatedAt()).isEqualTo(oldDate);
    }

    @Test
    @DisplayName("Événement en retard : une arrivée CANCELLED n'est pas réaffectée")
    void evenementEnRetard_annuleeNonReaffectee() {
        EmergencyArrival annulee = arrival(1L, ArrivalStatus.CANCELLED, 8);
        nouvelEvenement("e13");
        arriveeExistante(annulee);

        handler.handle(dispatch("e13", "AmbulanceAssigned", 1L, "9", "000 TUN 0000", 3));

        verify(emergencyArrivalRepository, never()).save(any());
        assertThat(annulee.getStatus()).isEqualTo(ArrivalStatus.CANCELLED);
        assertThat(annulee.getPlateNumber()).isNull();
    }

    @Test
    @DisplayName("Doublon d'eventId : l'événement est ignoré")
    void doublonEventId_ignore() {
        when(processedEventService.markProcessed("dup")).thenReturn(false);

        handler.handle(dispatch("dup", "AmbulanceAssigned", 1L, "7", null, 5));
        handler.handle(new EtaUpdatedEvent("dup", "EtaUpdated", 101L, 1L, 60, Instant.now()));
        handler.handle(new IncidentEvent("dup", "IncidentCancelled", 101L, Instant.now()));

        verifyNoInteractions(emergencyArrivalRepository, hospitalRepository);
    }

    @Test
    @DisplayName("Types non gérés (AmbulanceOnSite, IncidentReopened, type absent...) : ignorés")
    void typeInconnu_ignore() {
        nouvelEvenement("e14");
        nouvelEvenement("e15");
        nouvelEvenement("e16");

        handler.handle(dispatch("e14", "AmbulanceOnSite", 1L, "7", null, 5));
        handler.handle(new IncidentEvent("e15", "IncidentReopened", 101L, Instant.now()));
        handler.handle(dispatch("e16", null, 1L, "7", null, 5));

        verifyNoInteractions(emergencyArrivalRepository, hospitalRepository);
    }
}
