package com.najda.hospital_service.repository;

import com.najda.hospital_service.entity.Hospital;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Accès aux données des hôpitaux.
 * JpaRepository fournit déjà findAll, findById, save, existsById, deleteById, etc.
 */
@Repository
public interface HospitalRepository extends JpaRepository<Hospital, Long> {
}
