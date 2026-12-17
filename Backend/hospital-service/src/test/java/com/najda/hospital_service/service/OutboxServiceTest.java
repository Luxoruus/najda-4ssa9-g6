package com.najda.hospital_service.service;

import com.najda.hospital_service.config.RabbitConfig;
import com.najda.hospital_service.entity.OutboxEvent;
import com.najda.hospital_service.entity.OutboxStatus;
import com.najda.hospital_service.event.CapacityUpdatedEvent;
import com.najda.hospital_service.repository.OutboxEventRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.verify;

/**
 * Tests unitaires de l'écriture dans l'outbox : le repository est simulé avec Mockito,
 * le convertisseur JSON est le vrai (Jackson 3), sans contexte Spring.
 */
@ExtendWith(MockitoExtension.class)
class OutboxServiceTest {

    @Mock
    private OutboxEventRepository outboxEventRepository;

    private OutboxService outboxService;

    @BeforeEach
    void setUp() {
        // Même convertisseur que celui déclaré dans RabbitConfig
        outboxService = new OutboxService(outboxEventRepository, new RabbitConfig().jsonMessageConverter());
    }

    @Test
    @DisplayName("enqueue écrit une ligne PENDING avec la routing key et le payload JSON en camelCase")
    void enqueue_ligneOutboxPending() {
        CapacityUpdatedEvent event = CapacityUpdatedEvent.of(1L, "CHU Charles Nicolle", "TRAUMA", 20, 5);

        outboxService.enqueue(CapacityUpdatedEvent.ROUTING_KEY, event.eventId(), event);

        ArgumentCaptor<OutboxEvent> saved = ArgumentCaptor.forClass(OutboxEvent.class);
        verify(outboxEventRepository).save(saved.capture());
        OutboxEvent outbox = saved.getValue();
        assertThat(outbox.getEventId()).isEqualTo(event.eventId());
        assertThat(outbox.getRoutingKey()).isEqualTo("hospital.capacity.updated");
        assertThat(outbox.getStatus()).isEqualTo(OutboxStatus.PENDING);
        assertThat(outbox.getAttempts()).isZero();
        assertThat(outbox.getCreatedAt()).isNotNull();
        assertThat(outbox.getPublishedAt()).isNull();
        assertThat(outbox.getPayload())
                .contains("\"eventId\":\"" + event.eventId() + "\"")
                .contains("\"eventType\":\"CapacityUpdated\"")
                .contains("\"hospitalId\":1")
                .contains("\"hospitalName\":\"CHU Charles Nicolle\"")
                .contains("\"specialtyCode\":\"TRAUMA\"")
                .contains("\"totalBeds\":20")
                .contains("\"availableBeds\":5")
                .contains("\"occurredAt\":\"");   // date ISO en texte, pas un nombre
    }
}
