package com.najda.ambulancedispatch.repository;

import com.najda.ambulancedispatch.entity.OutboxEvent;
import com.najda.ambulancedispatch.entity.PublishStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface OutboxEventRepository extends JpaRepository<OutboxEvent, Long> {

    long countByPublishStatus(PublishStatus publishStatus);

    List<OutboxEvent> findByPublishStatusOrderByCreatedAtAsc(PublishStatus publishStatus);

    List<OutboxEvent> findAllByOrderByCreatedAtDesc();

    List<OutboxEvent> findByPatientIdOrderByCreatedAtDesc(Long patientId);
}
