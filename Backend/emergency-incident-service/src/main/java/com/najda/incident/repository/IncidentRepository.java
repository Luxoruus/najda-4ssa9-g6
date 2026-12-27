package com.najda.incident.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.najda.incident.entity.Incident;
import com.najda.incident.entity.enums.IncidentStatus;
import com.najda.incident.entity.enums.Priority;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface IncidentRepository extends JpaRepository<Incident, Long> {

    /** Incident encore actif d'un patient (au plus un). */
    Optional<Incident> findFirstByPatientIdAndStatusNotIn(Long patientId, Collection<IncidentStatus> finalStatuses);

    List<Incident> findAllByOrderByCreatedAtDesc();

    List<Incident> findByStatusOrderByCreatedAtDesc(IncidentStatus status);

    List<Incident> findByPriorityOrderByCreatedAtDesc(Priority priority);

    List<Incident> findByStatusAndPriorityOrderByCreatedAtDesc(IncidentStatus status, Priority priority);

    /** Incidents restes OPEN sans ambulance apres le delai de 60 s. */
    List<Incident> findByStatusAndCreatedAtBefore(IncidentStatus status, Instant limit);
}
