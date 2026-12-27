package com.najda.hospital_service.repository;

import com.najda.hospital_service.entity.ArrivalStatus;
import com.najda.hospital_service.entity.EmergencyArrival;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

/**
 * Accès aux données des arrivées d'urgence.
 * Le tri (ETA croissante, null en dernier) est fait dans le service.
 */
@Repository
public interface EmergencyArrivalRepository extends JpaRepository<EmergencyArrival, Long> {

    // Toutes les arrivées d'un hôpital
    List<EmergencyArrival> findByHospitalId(Long hospitalId);

    // Arrivées d'un hôpital ayant un état donné
    List<EmergencyArrival> findByHospitalIdAndStatus(Long hospitalId, ArrivalStatus status);

    // Une arrivée, seulement si elle concerne bien cet hôpital
    Optional<EmergencyArrival> findByIdAndHospitalId(Long id, Long hospitalId);

    // L'arrivée d'un incident dans un hôpital donné (au plus une, grâce à la contrainte d'unicité)
    Optional<EmergencyArrival> findByHospitalIdAndIncidentId(Long hospitalId, Long incidentId);

    // Toutes les arrivées liées à un incident, quel que soit l'hôpital
    List<EmergencyArrival> findByIncidentId(Long incidentId);

    // Toutes les arrivées dont l'état fait partie de la liste, quel que soit l'hôpital
    List<EmergencyArrival> findByStatusIn(Collection<ArrivalStatus> statuses);

    // Met à jour seulement les signes vitaux, et seulement si l'arrivée est toujours dans un des états donnés.
    // Un save() complet pourrait écraser un statut ou une ETA modifiés pendant l'appel REST.
    // Renvoie le nombre de lignes modifiées (0 si l'état a changé entre-temps).
    @Transactional
    @Modifying
    @Query("update EmergencyArrival a set a.lastVitalSigns = :vitalSigns, a.updatedAt = :updatedAt "
            + "where a.id = :id and a.status in :statuses")
    int updateVitalSigns(@Param("id") Long id,
                         @Param("vitalSigns") String vitalSigns,
                         @Param("updatedAt") LocalDateTime updatedAt,
                         @Param("statuses") Collection<ArrivalStatus> statuses);

    // Supprime toutes les arrivées d'un hôpital (utilisé avant de supprimer l'hôpital)
    void deleteByHospitalId(Long hospitalId);
}
