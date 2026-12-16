package com.najda.hospital_service.repository;

import com.najda.hospital_service.entity.Hospital;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Accès aux données des hôpitaux.
 * JpaRepository fournit déjà findAll, findById, save, existsById, deleteById, etc.
 */
@Repository
public interface HospitalRepository extends JpaRepository<Hospital, Long> {

    // Hôpitaux disposant d'un service d'urgences (requête générée à partir du nom de la méthode)
    List<Hospital> findByEmergencyServiceTrue();
}
