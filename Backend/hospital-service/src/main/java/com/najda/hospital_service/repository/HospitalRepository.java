package com.najda.hospital_service.repository;

import com.najda.hospital_service.entity.Hospital;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    // Hôpitaux avec service d'urgences ET au moins un lit libre pour la spécialité donnée.
    // Une seule requête (jointure lits -> hôpital -> spécialité) : pas de requête par hôpital (N+1).
    // Le code doit être fourni en majuscules, comme il est stocké (ex : TRAUMA).
    @Query("""
            SELECT DISTINCT b.hospital FROM BedAvailability b
            WHERE b.hospital.emergencyService = true
              AND b.specialty.code = :specialtyCode
              AND b.availableBeds > 0
            """)
    List<Hospital> findEmergencyHospitalsWithFreeBeds(@Param("specialtyCode") String specialtyCode);
}
