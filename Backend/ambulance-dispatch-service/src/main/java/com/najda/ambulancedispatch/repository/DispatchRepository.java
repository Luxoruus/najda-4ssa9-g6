package com.najda.ambulancedispatch.repository;

import com.najda.ambulancedispatch.entity.Dispatch;
import com.najda.ambulancedispatch.entity.DispatchStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DispatchRepository extends JpaRepository<Dispatch, Long> {

    boolean existsByAmbulanceId(Long ambulanceId);

    boolean existsByPatientIdAndStatusIn(Long patientId, Collection<DispatchStatus> statuses);

    Optional<Dispatch> findFirstByPatientIdAndStatusInOrderByAssignedAtDesc(
            Long patientId, Collection<DispatchStatus> statuses);

    List<Dispatch> findByPatientIdOrderByAssignedAtDesc(Long patientId);

    Optional<Dispatch> findFirstByIncidentIdOrderByAssignedAtDesc(Long incidentId);

    Optional<Dispatch> findFirstByAmbulanceIdAndStatusInOrderByAssignedAtDesc(
            Long ambulanceId, Collection<DispatchStatus> statuses);

    long countByStatus(DispatchStatus status);

    @Query("""
            SELECT DISTINCT d FROM Dispatch d
            LEFT JOIN FETCH d.ambulance
            WHERE (:status IS NULL OR d.status = :status)
              AND (:patientId IS NULL OR d.patientId = :patientId)
              AND (:ambulanceId IS NULL OR d.ambulance.id = :ambulanceId)
              AND (:hospitalId IS NULL OR d.hospitalId = :hospitalId)
              AND (:incidentId IS NULL OR d.incidentId = :incidentId)
            ORDER BY d.assignedAt DESC
            """)
    List<Dispatch> search(
            @Param("status") DispatchStatus status,
            @Param("patientId") Long patientId,
            @Param("ambulanceId") Long ambulanceId,
            @Param("hospitalId") Long hospitalId,
            @Param("incidentId") Long incidentId);
}
