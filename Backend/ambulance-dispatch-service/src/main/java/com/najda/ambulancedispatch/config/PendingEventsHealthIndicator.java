package com.najda.ambulancedispatch.config;

import com.najda.ambulancedispatch.entity.PublishStatus;
import com.najda.ambulancedispatch.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.stereotype.Component;

/**
 * HealthIndicator personnalisé (visible dans /actuator/health sous "pendingEvents").
 * Reste UP même si RabbitMQ est arrêté : les événements restent en PENDING_PUBLISH dans l'outbox.
 */
@Component
@RequiredArgsConstructor
public class PendingEventsHealthIndicator implements HealthIndicator {

    private final OutboxEventRepository outboxEventRepository;

    @Override
    public Health health() {
        long pending = outboxEventRepository.countByPublishStatus(PublishStatus.PENDING_PUBLISH);
        return Health.up()
                .withDetail("pendingEvents", pending)
                .withDetail("message", pending == 0
                        ? "Tous les événements dispatch ont été publiés"
                        : pending + " événement(s) en attente de republication sur RabbitMQ")
                .build();
    }
}
