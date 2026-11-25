package com.najda.incident.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.najda.incident.entity.IncidentStatusHistory;

import java.util.List;

public interface IncidentStatusHistoryRepository extends JpaRepository<IncidentStatusHistory, Long> {

    List<IncidentStatusHistory> findByIncidentIdOrderByChangedAtAsc(Long incidentId);
}
