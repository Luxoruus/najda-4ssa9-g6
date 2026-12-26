package com.najda.hospital_service.repository;

import com.najda.hospital_service.entity.Equipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Accès aux données des équipements.
 */
@Repository
public interface EquipmentRepository extends JpaRepository<Equipment, Long> {

    // Tous les équipements d'un hôpital, triés par type puis par id
    List<Equipment> findByHospitalIdOrderByTypeAscIdAsc(Long hospitalId);

    // Un équipement, seulement s'il appartient bien à cet hôpital
    Optional<Equipment> findByIdAndHospitalId(Long id, Long hospitalId);

    // Supprime tous les équipements d'un hôpital (utilisé avant de supprimer l'hôpital)
    void deleteByHospitalId(Long hospitalId);
}
