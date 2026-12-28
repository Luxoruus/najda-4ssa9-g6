package com.najda.ambulancedispatch;

import com.najda.ambulancedispatch.config.RabbitConfig;
import com.najda.ambulancedispatch.entity.*;
import com.najda.ambulancedispatch.event.*;
import com.najda.ambulancedispatch.repository.*;
import com.najda.ambulancedispatch.service.DispatchService;
import com.najda.ambulancedispatch.util.GeoUtils;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;

/** Positions GPS et arrivée traitées en même temps, avec de vraies transactions (H2). */
@SpringBootTest
class ArrivalConcurrencyTest {

    @Autowired private DispatchService dispatchService;
    @Autowired private DispatchEventListener listener;
    @Autowired private DispatchRepository dispatchRepository;
    @Autowired private AmbulanceRepository ambulanceRepository;
    @Autowired private OutboxEventRepository outboxEventRepository;
    @Autowired private ProcessedEventRepository processedEventRepository;
    @Autowired private PlatformTransactionManager transactionManager;
    @Autowired private ObjectMapper mapper;
    @MockitoSpyBean private EventPublisher eventPublisher;

    private Long ambulanceId;
    private Long dispatchId;

    @BeforeEach
    void setUp() {
        clean();
        Ambulance ambulance = new Ambulance();
        ambulance.setPlateNumber("SAMU-RACE-01");
        ambulance.setType(AmbulanceType.BASIC);
        ambulance.setStatus(AmbulanceStatus.BUSY);
        ambulance.setBaseName("Base");
        ambulance.setLocation(GeoUtils.toPoint(36.8065, 10.1580));
        ambulanceId = ambulanceRepository.save(ambulance).getId();

        Dispatch dispatch = new Dispatch();
        dispatch.setPatientId(303L);
        dispatch.setAmbulance(ambulanceRepository.findById(ambulanceId).orElseThrow());
        dispatch.setStatus(DispatchStatus.EN_ROUTE);
        dispatch.setPickupLat(36.8100);
        dispatch.setPickupLng(10.1600);
        dispatch.setAssignedAt(Instant.now());
        dispatchId = dispatchRepository.save(dispatch).getId();
    }

    @AfterEach
    void clean() {
        outboxEventRepository.deleteAll();
        processedEventRepository.deleteAll();
        dispatchRepository.deleteAll();
        ambulanceRepository.deleteAll();
    }

    private DispatchStatus status() {
        return dispatchRepository.findById(dispatchId).orElseThrow().getStatus();
    }

    private AmbulanceArrivedEvent arrival() {
        return new AmbulanceArrivedEvent(
                "evt-race-arrival", ambulanceId, dispatchId, null, "303", 36.81, 10.16, "PATIENT");
    }

    @Test
    @DisplayName("Position validée pendant l'arrivée : l'arrivée est rejouée et appliquée")
    void positionCommittedDuringArrival_arrivalIsRetried() {
        AtomicBoolean interfere = new AtomicBoolean(true);
        doAnswer(invocation -> {
            if (interfere.getAndSet(false)) {
                CompletableFuture.runAsync(() ->
                        dispatchService.updateAmbulancePosition(ambulanceId, 36.8095, 10.1595)).get(5, TimeUnit.SECONDS);
            }
            return invocation.callRealMethod();
        }).when(eventPublisher).publishDispatchEvent(
                eq("AmbulanceOnSite"), eq(RabbitConfig.RK_AMBULANCE_ONSITE), any(), any());

        listener.onAmbulanceArrived(arrival());

        assertThat(status()).isEqualTo(DispatchStatus.ON_SITE);
        assertThat(processedEventRepository.existsByEventId("evt-race-arrival")).isTrue();
    }

    @Test
    @DisplayName("Position périmée validée après l'arrivée : rejetée, le statut reste ON_SITE")
    void stalePositionCommittedAfterArrival_cannotOverwriteStatus() {
        TransactionTemplate outer = new TransactionTemplate(transactionManager);
        TransactionTemplate inner = new TransactionTemplate(transactionManager);
        inner.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);

        assertThatThrownBy(() -> outer.executeWithoutResult(tx -> {
            // la transaction de position lit la mission et l'ambulance avant l'arrivée
            dispatchRepository.findById(dispatchId).orElseThrow().getAmbulance().getPlateNumber();
            inner.executeWithoutResult(t -> listener.onAmbulanceArrived(arrival()));
            dispatchService.updateAmbulancePosition(ambulanceId, 36.8095, 10.1595);
        })).isInstanceOf(OptimisticLockingFailureException.class);

        assertThat(status()).isEqualTo(DispatchStatus.ON_SITE);
    }

    @Test
    @DisplayName("EN_ROUTE publie AmbulanceEnRoute avec les coordonnées enregistrées de la mission")
    void enRoute_publishesEventWithMissionCoordinates() {
        Dispatch dispatch = dispatchRepository.findById(dispatchId).orElseThrow();
        dispatch.setStatus(DispatchStatus.ASSIGNED);
        dispatch.setIncidentId(4004L);
        dispatchRepository.save(dispatch);

        dispatchService.updateStatus(dispatchId, DispatchStatus.EN_ROUTE);

        OutboxEvent event = outboxEventRepository.findByPatientIdOrderByCreatedAtDesc(303L).get(0);
        assertThat(event.getEventType()).isEqualTo("AmbulanceEnRoute");
        assertThat(event.getRoutingKey()).isEqualTo("dispatch.ambulance.enroute");
        var payload = mapper.readTree(event.getPayloadJson());
        assertThat(payload.get("ambulanceId").asLong()).isEqualTo(ambulanceId);
        assertThat(payload.get("dispatchId").asLong()).isEqualTo(dispatchId);
        assertThat(payload.get("incidentId").asLong()).isEqualTo(4004L);
        assertThat(payload.get("destinationLatitude").asDouble()).isEqualTo(36.8100);
        assertThat(payload.get("destinationLongitude").asDouble()).isEqualTo(10.1600);
        assertThat(payload.get("ambulanceLatitude").asDouble()).isEqualTo(36.8065);
        assertThat(payload.get("occurredAt").isNull()).isFalse();
    }
}
