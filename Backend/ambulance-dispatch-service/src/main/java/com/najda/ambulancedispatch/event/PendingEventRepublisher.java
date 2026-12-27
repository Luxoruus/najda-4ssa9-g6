package com.najda.ambulancedispatch.event;

import com.najda.ambulancedispatch.entity.OutboxEvent;
import com.najda.ambulancedispatch.entity.PublishStatus;
import com.najda.ambulancedispatch.repository.OutboxEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Tâche de fond (toutes les 30s) : republie les événements de l'outbox restés en PENDING_PUBLISH
 * lorsque RabbitMQ redevient disponible (même pattern que PendingAnomalyRepublisher).
 */
@Component
@RequiredArgsConstructor
public class PendingEventRepublisher {

    private final OutboxEventRepository outboxEventRepository;
    private final EventPublisher eventPublisher;

    @Scheduled(fixedDelay = 30_000)
    public void republishPending() {
        List<OutboxEvent> pending = outboxEventRepository.findByPublishStatusOrderByCreatedAtAsc(PublishStatus.PENDING_PUBLISH);
        for (OutboxEvent event : pending) {
            if (!eventPublisher.republish(event)) {
                break;
            }
        }
    }
}
