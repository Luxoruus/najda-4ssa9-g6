package com.najda.hospital_service.service;

import com.najda.hospital_service.config.RabbitConfig;
import com.najda.hospital_service.entity.OutboxEvent;
import com.najda.hospital_service.entity.OutboxStatus;
import com.najda.hospital_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Relais de l'outbox : toutes les 2 secondes, publie sur l'exchange "hospital.events"
 * les événements PENDING, dans l'ordre de création, puis les passe en PUBLISHED.
 *
 * Si RabbitMQ est injoignable, l'événement reste PENDING (attempts + 1), un seul
 * avertissement est écrit pour le passage, et l'envoi est retenté au passage suivant.
 * Désactivable avec hospital.outbox.enabled=false (OUTBOX_ENABLED=false).
 */
@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "hospital.outbox.enabled", havingValue = "true", matchIfMissing = true)
public class OutboxRelay {

    private final OutboxEventRepository outboxEventRepository;
    private final RabbitTemplate rabbitTemplate;

    @Scheduled(fixedDelay = 2000)
    public void publishPending() {
        try {
            List<OutboxEvent> pending = outboxEventRepository.findTop100ByStatusOrderByIdAsc(OutboxStatus.PENDING);
            for (OutboxEvent event : pending) {
                if (!publish(event)) {
                    // Échec : on s'arrête pour garder l'ordre ; les suivants attendront le prochain passage
                    break;
                }
            }
        } catch (Exception ex) {
            // Ex : base indisponible. Le relais ne doit jamais s'arrêter.
            log.warn("Relais outbox : passage interrompu ({}), nouvel essai dans 2 s", ex.getMessage());
        }
    }

    // Envoie un événement. Renvoie true si l'envoi a réussi.
    private boolean publish(OutboxEvent event) {
        event.setAttempts(event.getAttempts() + 1);
        try {
            rabbitTemplate.send(RabbitConfig.HOSPITAL_EXCHANGE, event.getRoutingKey(), toMessage(event));
        } catch (Exception ex) {
            // Un seul avertissement, sans trace de pile
            log.warn("Relais outbox : publication de {} impossible ({}), événement laissé en PENDING "
                    + "(tentative {})", event.getEventId(), ex.getMessage(), event.getAttempts());
            outboxEventRepository.save(event);
            return false;
        }
        event.setStatus(OutboxStatus.PUBLISHED);
        event.setPublishedAt(LocalDateTime.now());
        outboxEventRepository.save(event);
        log.debug("Événement {} publié sur {} ({})",
                event.getEventId(), RabbitConfig.HOSPITAL_EXCHANGE, event.getRoutingKey());
        return true;
    }

    // Message AMQP : payload JSON tel quel, type application/json, identifiant = eventId
    private Message toMessage(OutboxEvent event) {
        return MessageBuilder.withBody(event.getPayload().getBytes(StandardCharsets.UTF_8))
                .setContentType(MessageProperties.CONTENT_TYPE_JSON)
                .setContentEncoding(StandardCharsets.UTF_8.name())
                .setMessageId(event.getEventId())
                .build();
    }
}
