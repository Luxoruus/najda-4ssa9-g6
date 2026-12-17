package com.najda.hospital_service.service;

import com.najda.hospital_service.entity.OutboxEvent;
import com.najda.hospital_service.entity.OutboxStatus;
import com.najda.hospital_service.repository.OutboxEventRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.net.ConnectException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires du relais de l'outbox : repository et RabbitTemplate simulés avec Mockito
 * (aucune base de données, aucun RabbitMQ, aucun contexte Spring).
 */
@ExtendWith(MockitoExtension.class)
class OutboxRelayTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    @Mock
    private RabbitTemplate rabbitTemplate;

    @InjectMocks
    private OutboxRelay outboxRelay;

    private OutboxEvent pending(Long id, String eventId) {
        OutboxEvent event = new OutboxEvent();
        event.setId(id);
        event.setEventId(eventId);
        event.setRoutingKey("hospital.capacity.updated");
        event.setPayload("{\"eventId\":\"" + eventId + "\",\"eventType\":\"CapacityUpdated\"}");
        event.setStatus(OutboxStatus.PENDING);
        event.setCreatedAt(LocalDateTime.now());
        event.setAttempts(0);
        return event;
    }

    @Test
    @DisplayName("Envoi réussi : PENDING -> PUBLISHED, message JSON envoyé sur hospital.events")
    void envoiReussi_published() {
        OutboxEvent event = pending(1L, "evt-1");
        when(outboxEventRepository.findTop100ByStatusOrderByIdAsc(OutboxStatus.PENDING)).thenReturn(List.of(event));

        outboxRelay.publishPending();

        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(rabbitTemplate).send(eq("hospital.events"), eq("hospital.capacity.updated"), message.capture());
        assertThat(new String(message.getValue().getBody(), StandardCharsets.UTF_8)).isEqualTo(event.getPayload());
        assertThat(message.getValue().getMessageProperties().getContentType()).isEqualTo("application/json");
        assertThat(message.getValue().getMessageProperties().getMessageId()).isEqualTo("evt-1");

        assertThat(event.getStatus()).isEqualTo(OutboxStatus.PUBLISHED);
        assertThat(event.getPublishedAt()).isNotNull();
        assertThat(event.getAttempts()).isEqualTo(1);
        verify(outboxEventRepository).save(event);
    }

    @Test
    @DisplayName("Envoi en échec : reste PENDING, attempts + 1, aucune exception, arrêt du passage")
    void envoiEchoue_resteEnPending() {
        OutboxEvent premier = pending(1L, "evt-1");
        OutboxEvent second = pending(2L, "evt-2");
        premier.setAttempts(2);
        when(outboxEventRepository.findTop100ByStatusOrderByIdAsc(OutboxStatus.PENDING))
                .thenReturn(List.of(premier, second));
        doThrow(new AmqpConnectException(new ConnectException("Connection refused")))
                .when(rabbitTemplate).send(anyString(), anyString(), any(Message.class));

        // Le relais ne doit jamais lever d'exception
        assertThatCode(() -> outboxRelay.publishPending()).doesNotThrowAnyException();

        assertThat(premier.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(premier.getAttempts()).isEqualTo(3);
        assertThat(premier.getPublishedAt()).isNull();
        verify(outboxEventRepository).save(premier);
        // Un seul essai par passage : le second n'est pas tenté (ordre conservé)
        verify(rabbitTemplate, times(1)).send(anyString(), anyString(), any(Message.class));
        assertThat(second.getAttempts()).isZero();
        verify(outboxEventRepository, never()).save(second);
    }

    @Test
    @DisplayName("Base indisponible pendant le passage : aucune exception ne sort du relais")
    void erreurBase_aucuneException() {
        when(outboxEventRepository.findTop100ByStatusOrderByIdAsc(OutboxStatus.PENDING))
                .thenThrow(new RuntimeException("Base indisponible"));

        assertThatCode(() -> outboxRelay.publishPending()).doesNotThrowAnyException();
        verify(rabbitTemplate, never()).send(anyString(), anyString(), any(Message.class));
    }
}
