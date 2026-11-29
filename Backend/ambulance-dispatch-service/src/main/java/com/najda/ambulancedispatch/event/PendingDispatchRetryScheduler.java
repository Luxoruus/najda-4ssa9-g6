package com.najda.ambulancedispatch.event;

import com.najda.ambulancedispatch.dto.AutoDispatchRequest;
import com.najda.ambulancedispatch.entity.PendingIncidentRetry;
import com.najda.ambulancedispatch.repository.PendingIncidentRetryRepository;
import com.najda.ambulancedispatch.service.DispatchService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

/**
 * Dossier 6.5 : lorsqu'aucune ambulance n'est disponible, réessaie toutes les 30s (max 5 essais).
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class PendingDispatchRetryScheduler {

    private static final int MAX_ATTEMPTS = 5;

    private final PendingIncidentRetryRepository retryRepository;
    private final DispatchService dispatchService;

    @Scheduled(fixedDelay = 30_000)
    public void retryPendingDispatches() {
        List<PendingIncidentRetry> pending = retryRepository
                .findByResolvedFalseAndAttemptsLessThanAndNextRetryAtBefore(MAX_ATTEMPTS, Instant.now());
        for (PendingIncidentRetry item : pending) {
            try {
                dispatchService.autoDispatch(new AutoDispatchRequest(
                        item.getPatientId(),
                        item.getIncidentId(),
                        item.getPickupLat(),
                        item.getPickupLng(),
                        item.getPatientAddress(),
                        item.getSeverity(),
                        item.getRequiredType(),
                        item.getRequiredSpecialty(),
                        null
                ));
                item.setResolved(true);
            } catch (Exception ex) {
                item.setAttempts(item.getAttempts() + 1);
                item.setNextRetryAt(Instant.now().plusSeconds(30));
                log.debug("Retry {}/{} échoué pour patientId={}: {}",
                        item.getAttempts(), MAX_ATTEMPTS, item.getPatientId(), ex.getMessage());
            }
            retryRepository.save(item);
        }
    }
}
