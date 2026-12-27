package com.najda.hospital_service.service;

import com.najda.hospital_service.entity.OutboxEvent;
import com.najda.hospital_service.entity.OutboxStatus;
import com.najda.hospital_service.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

/**
 * Écriture des événements à publier dans l'outbox (table "outbox_event").
 * Rien n'est envoyé ici : c'est le relais (OutboxRelay) qui publie ensuite sur RabbitMQ.
 */
@Service
@RequiredArgsConstructor
public class OutboxService {

    private final OutboxEventRepository outboxEventRepository;

    // Même convertisseur JSON (Jackson 3) que pour les messages reçus
    private final MessageConverter jsonMessageConverter;

    // Ajoute un événement en PENDING.
    // MANDATORY : doit être appelé dans la transaction de la mise à jour métier,
    // pour que l'événement et la mise à jour soient enregistrés ensemble (ou pas du tout).
    @Transactional(propagation = Propagation.MANDATORY)
    public void enqueue(String routingKey, String eventId, Object event) {
        OutboxEvent outbox = new OutboxEvent();
        outbox.setEventId(eventId);
        outbox.setRoutingKey(routingKey);
        outbox.setPayload(toJson(event));
        outbox.setStatus(OutboxStatus.PENDING);
        outbox.setCreatedAt(LocalDateTime.now());
        outbox.setAttempts(0);
        outboxEventRepository.save(outbox);
    }

    // Sérialise l'événement en JSON avec le convertisseur RabbitMQ
    private String toJson(Object event) {
        Message message = jsonMessageConverter.toMessage(event, new MessageProperties());
        return new String(message.getBody(), StandardCharsets.UTF_8);
    }
}
