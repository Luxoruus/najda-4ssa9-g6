package com.najda.healthmonitoring.event;

import com.najda.healthmonitoring.config.RabbitConfig;
import com.najda.healthmonitoring.entity.Anomaly;
import com.najda.healthmonitoring.entity.AnomalyType;
import com.najda.healthmonitoring.entity.PublishStatus;
import com.najda.healthmonitoring.repository.AnomalyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
@Slf4j
public class EventPublisher {

    private final RabbitTemplate rabbitTemplate;
    private final AnomalyRepository anomalyRepository;

    /**
     * Publie l'anomalie sur RabbitMQ.
     * Succès : statut PUBLISHED. Broker indisponible : l'anomalie reste en PENDING_PUBLISH
     * et sera republiée par PendingAnomalyRepublisher.
     */
    public boolean publish(Anomaly anomaly) {
        try {
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, routingKey(anomaly.getType()),
                    MonitoringEvent.from(anomaly));
            anomaly.setPublishStatus(PublishStatus.PUBLISHED);
            anomalyRepository.save(anomaly);
            log.info("Événement {} publié pour le patient {}", anomaly.getType(), anomaly.getPatientId());
            return true;
        } catch (AmqpException ex) {
            log.warn("RabbitMQ indisponible, anomalie {} gardée en PENDING_PUBLISH : {}", anomaly.getId(), ex.getMessage());
            return false;
        }
    }

    private String routingKey(AnomalyType type) {
        return switch (type) {
            case FALL -> RabbitConfig.RK_FALL;
            case VITAL_SIGN -> RabbitConfig.RK_VITALS;
            case SOS -> RabbitConfig.RK_SOS;
        };
    }
}
