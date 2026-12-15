package com.najda.healthmonitoring.config;

import com.najda.healthmonitoring.entity.PublishStatus;
import com.najda.healthmonitoring.repository.AnomalyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * HealthIndicator personnalisé : nombre d'anomalies pas encore publiées sur RabbitMQ.
 * Il reste UP même avec des événements en attente, car le service continue de recevoir
 * les mesures et republie les anomalies dès le retour du broker.
 * Visible dans /actuator/health sous le nom "pendingEvents".
 */
@Component
@RequiredArgsConstructor
public class PendingEventsHealthIndicator implements HealthIndicator {

    private final AnomalyRepository anomalyRepository;

    @Override
    public Health health() {
        long pending = anomalyRepository.countByPublishStatus(PublishStatus.PENDING_PUBLISH);
        return Health.up()
                .withDetail("pendingAnomalies", pending)
                .withDetail("message", pending == 0
                        ? "Tous les événements ont été publiés"
                        : pending + " anomalie(s) en attente de publication sur RabbitMQ")
                .build();
    }
}
