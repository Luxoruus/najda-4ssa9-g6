package com.najda.hospital_service.repository;

import com.najda.hospital_service.entity.OutboxEvent;
import com.najda.hospital_service.entity.OutboxStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Accès aux événements de l'outbox.
 */
@Repository
public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    // Les 100 plus anciens événements dans un état donné, dans l'ordre de création
    List<OutboxEvent> findTop100ByStatusOrderByIdAsc(OutboxStatus status);
}
