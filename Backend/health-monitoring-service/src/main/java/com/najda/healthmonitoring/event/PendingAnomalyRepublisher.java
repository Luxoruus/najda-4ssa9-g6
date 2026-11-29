package com.najda.healthmonitoring.event;

import com.najda.healthmonitoring.entity.Anomaly;
import com.najda.healthmonitoring.entity.PublishStatus;
import com.najda.healthmonitoring.repository.AnomalyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

/** Tâche de fond : republie toutes les 30 s les anomalies restées en PENDING_PUBLISH */
@Component
@RequiredArgsConstructor
public class PendingAnomalyRepublisher {

    private final AnomalyRepository anomalyRepository;
    private final EventPublisher eventPublisher;

    @Scheduled(fixedDelay = 30_000)
    public void republishPending() {
        List<Anomaly> pending = anomalyRepository.findByPublishStatusOrderByDetectedAtAsc(PublishStatus.PENDING_PUBLISH);
        for (Anomaly anomaly : pending) {
            // Si le broker est toujours arrêté, inutile d'essayer les suivantes
            if (!eventPublisher.publish(anomaly)) {
                break;
            }
        }
    }
}
