package com.najda.notification.messaging;

import com.najda.notification.config.RabbitConfig;
import com.najda.notification.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

import java.util.Map;

/**
 * Lit les messages en JSON brut (Map) : chaque service a son propre format d'evenement,
 * et l'en-tete __TypeId__ contient le nom d'une classe d'un autre service.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class NajdaEventListener {

    private final NotificationService notificationService;
    private final JsonMapper jsonMapper;

    @RabbitListener(queues = {RabbitConfig.INCIDENT_QUEUE, RabbitConfig.DISPATCH_QUEUE, RabbitConfig.TRACKING_QUEUE})
    public void onEvent(Message message) {
        @SuppressWarnings("unchecked")
        Map<String, Object> payload = jsonMapper.readValue(message.getBody(), Map.class);
        String eventType = EventTypes.resolve(payload.get("eventType"),
                message.getMessageProperties().getReceivedRoutingKey());
        if (eventType == null) {
            log.debug("Message ignore (type inconnu) : {}", message.getMessageProperties().getReceivedRoutingKey());
            return;
        }
        notificationService.handleEvent(eventType, payload);
    }
}
