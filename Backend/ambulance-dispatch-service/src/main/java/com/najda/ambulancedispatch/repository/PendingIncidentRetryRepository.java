package com.najda.ambulancedispatch.repository;

import com.najda.ambulancedispatch.entity.PendingIncidentRetry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface PendingIncidentRetryRepository extends JpaRepository<PendingIncidentRetry, Long> {

    List<PendingIncidentRetry> findByResolvedFalseAndAttemptsLessThanAndNextRetryAtBefore(
            int maxAttempts, Instant now);

    boolean existsByIncidentIdAndResolvedFalse(Long incidentId);

    List<PendingIncidentRetry> findByIncidentIdAndResolvedFalse(Long incidentId);

    List<PendingIncidentRetry> findByPatientIdAndResolvedFalse(Long patientId);
}
