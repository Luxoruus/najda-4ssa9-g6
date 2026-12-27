package com.najda.ambulancedispatch.event;

import com.najda.ambulancedispatch.config.RabbitConfig;
import com.najda.ambulancedispatch.entity.Ambulance;
import com.najda.ambulancedispatch.entity.Dispatch;
import com.najda.ambulancedispatch.entity.DispatchStatus;
import com.najda.ambulancedispatch.entity.OutboxEvent;
import com.najda.ambulancedispatch.repository.OutboxEventRepository;
import com.najda.ambulancedispatch.util.GeoUtils;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.test.util.ReflectionTestUtils;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class EventPublisherTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private EventPublisher publisher;

    @BeforeEach
    void setUp() {
        RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);
        OutboxEventRepository outboxRepo = mock(OutboxEventRepository.class);
        when(outboxRepo.save(any(OutboxEvent.class))).thenAnswer(inv -> inv.getArgument(0));

        publisher = new EventPublisher(rabbitTemplate, outboxRepo, objectMapper);
        ReflectionTestUtils.setField(publisher, "publishEnabled", false);
    }

    private Dispatch sampleDispatch(DispatchStatus status, Double hospitalLat, Double hospitalLng) {
        Ambulance ambulance = new Ambulance();
        ambulance.setId(5L);
        ambulance.setPlateNumber("SAMU-05");
        ambulance.setLocation(GeoUtils.toPoint(36.8065, 10.1580));

        Dispatch dispatch = new Dispatch();
        dispatch.setId(42L);
        dispatch.setPatientId(101L);
        dispatch.setIncidentId(2001L);
        dispatch.setAmbulance(ambulance);
        dispatch.setStatus(status);
        dispatch.setPickupLat(36.8190);
        dispatch.setPickupLng(10.1650);
        dispatch.setHospitalId(2L);
        dispatch.setHospitalName("CHU La Rabta");
        dispatch.setHospitalLat(hospitalLat);
        dispatch.setHospitalLng(hospitalLng);
        return dispatch;
    }

    @Test
    @DisplayName("dispatch.transport.started : envoie null si les coordonnées hôpital manquent (jamais les coords patient)")
    void transportStarted_withoutHospitalCoordinates_emitsNullDestination() {
        Dispatch dispatch = sampleDispatch(DispatchStatus.TRANSPORTING, null, null);

        OutboxEvent event = publisher.publishDispatchEvent(
                "PatientTransportStarted", RabbitConfig.RK_TRANSPORT_STARTED, dispatch, "Transport démarré");

        JsonNode payload = objectMapper.readTree(event.getPayloadJson());
        assertThat(payload.get("destinationLatitude").isNull()).isTrue();
        assertThat(payload.get("destinationLongitude").isNull()).isTrue();
    }

    @Test
    @DisplayName("dispatch.transport.started : envoie les coordonnées hôpital lorsqu'elles sont renseignées")
    void transportStarted_withHospitalCoordinates_emitsHospitalDestination() {
        Dispatch dispatch = sampleDispatch(DispatchStatus.TRANSPORTING, 36.8033, 10.1530);

        OutboxEvent event = publisher.publishDispatchEvent(
                "PatientTransportStarted", RabbitConfig.RK_TRANSPORT_STARTED, dispatch, "Transport démarré");

        JsonNode payload = objectMapper.readTree(event.getPayloadJson());
        assertThat(payload.get("destinationLatitude").asDouble()).isEqualTo(36.8033);
        assertThat(payload.get("destinationLongitude").asDouble()).isEqualTo(10.1530);
    }

    @Test
    @DisplayName("dispatch.ambulance.assigned : envoie les coordonnées pickup du patient")
    void ambulanceAssigned_emitsPickupDestination() {
        Dispatch dispatch = sampleDispatch(DispatchStatus.ASSIGNED, null, null);

        OutboxEvent event = publisher.publishDispatchEvent(
                "AmbulanceAssigned", RabbitConfig.RK_AMBULANCE_ASSIGNED, dispatch, "Ambulance assignée");

        JsonNode payload = objectMapper.readTree(event.getPayloadJson());
        assertThat(payload.get("destinationLatitude").asDouble()).isEqualTo(36.8190);
        assertThat(payload.get("destinationLongitude").asDouble()).isEqualTo(10.1650);
    }
}
