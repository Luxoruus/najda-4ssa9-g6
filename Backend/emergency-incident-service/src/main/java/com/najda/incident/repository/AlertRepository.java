package com.najda.incident.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.najda.incident.entity.Alert;
import com.najda.incident.entity.enums.AlertStatus;

import java.time.Instant;
import java.util.List;

public interface AlertRepository extends JpaRepository<Alert, Long> {

    List<Alert> findByStatusOrderByCreatedAtDesc(AlertStatus status);

    List<Alert> findAllByOrderByCreatedAtDesc();

    /** Alertes dont le delai d'annulation de 30 s est ecoule. */
    List<Alert> findByStatusAndExpiresAtBefore(AlertStatus status, Instant now);

    boolean existsBySourceEventId(String sourceEventId);
}
