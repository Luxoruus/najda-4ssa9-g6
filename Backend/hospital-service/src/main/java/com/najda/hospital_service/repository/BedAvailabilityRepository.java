package com.najda.hospital_service.repository;

import com.najda.hospital_service.entity.BedAvailability;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Accès aux données de disponibilité des lits.
 */
@Repository
public interface BedAvailabilityRepository extends JpaRepository<BedAvailability, Long> {

    // Toutes les lignes de lits d'un hôpital.
    // @EntityGraph charge la spécialité dans la même requête (évite une requête par ligne).
    @EntityGraph(attributePaths = "specialty")
    List<BedAvailability> findByHospitalIdOrderBySpecialtyCodeAsc(Long hospitalId);

    // La ligne d'un hôpital pour une spécialité donnée (au plus une, grâce à la contrainte d'unicité)
    Optional<BedAvailability> findByHospitalIdAndSpecialtyId(Long hospitalId, Long specialtyId);

    // Supprime toutes les lignes de lits d'un hôpital (utilisé avant de supprimer l'hôpital)
    void deleteByHospitalId(Long hospitalId);
}
