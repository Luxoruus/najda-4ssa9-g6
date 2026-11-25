package com.najda.incident.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.najda.incident.entity.ProcessedEvent;

public interface ProcessedEventRepository extends JpaRepository<ProcessedEvent, String> {
}
