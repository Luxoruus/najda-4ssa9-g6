package com.najda.incident.event;

import com.najda.incident.config.RabbitConfig;
import com.najda.incident.entity.OutboxEvent;
import com.najda.incident.entity.enums.OutboxStatus;
import com.najda.incident.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;

/**
 * Toutes les 2 s : publie les evenements PENDING de l'outbox puis les passe en SENT.
 * Si RabbitMQ est arrete, ils restent PENDING et repartent au passage suivant.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OutboxRelay {

    private final OutboxEventRepository outboxRepository;
    private final RabbitTemplate rabbitTemplate;

    @Scheduled(fixedDelay = 2000)
    @Transactional
    public void publishPending() {
        for (OutboxEvent event : outboxRepository.findTop50ByStatusOrderByCreatedAtAsc(OutboxStatus.PENDING)) {
            try {
                // Le payload est deja du JSON : on l'envoie tel quel (sans le re-serialiser)
                Message message = MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                        .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                        .setContentEncoding(StandardCharsets.UTF_8.name())
                        .setMessageId(event.getEventId())
                        .setType(event.getEventType())
                        .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                        .build();
                rabbitTemplate.send(RabbitConfig.INCIDENT_EXCHANGE, event.getRoutingKey(), message);
                event.setStatus(OutboxStatus.SENT);
            } catch (AmqpException e) {
                log.warn("RabbitMQ indisponible : {} {} sera republie plus tard", event.getEventType(), event.getEventId());
                return;
            }
        }
    }
}
