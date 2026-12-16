package com.najda.hospital_service.event;

import com.najda.hospital_service.config.RabbitConfig;
import com.najda.hospital_service.service.ArrivalEventHandler;
import lombok.RequiredArgsConstructor;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Écouteurs RabbitMQ : un par file. Ils ne font que transmettre l'événement au service.
 * En cas d'erreur, le message est rejeté sans être remis dans la file
 * (spring.rabbitmq.listener.simple.default-requeue-rejected=false).
 */
@Component
@RequiredArgsConstructor
public class ArrivalEventListener {

    private final ArrivalEventHandler arrivalEventHandler;

    // Événements du dispatch (affectation, départ, livraison, annulation...)
    @RabbitListener(queues = RabbitConfig.DISPATCH_QUEUE)
    public void onDispatchEvent(DispatchEvent event) {
        arrivalEventHandler.handle(event);
    }

    // Mises à jour d'ETA du suivi en direct
    @RabbitListener(queues = RabbitConfig.TRACKING_QUEUE)
    public void onEtaUpdated(EtaUpdatedEvent event) {
        arrivalEventHandler.handle(event);
    }

    // Annulation ou clôture d'un incident
    @RabbitListener(queues = RabbitConfig.INCIDENT_QUEUE)
    public void onIncidentEvent(IncidentEvent event) {
        arrivalEventHandler.handle(event);
    }
}
