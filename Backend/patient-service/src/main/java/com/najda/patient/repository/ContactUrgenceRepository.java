package com.najda.patient.repository;

import com.najda.patient.entity.ContactUrgence;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ContactUrgenceRepository extends JpaRepository<ContactUrgence, Long> {

    // "PatientId" = champ id de la relation patient
    List<ContactUrgence> findByPatientIdOrderByIdAsc(Long patientId);

    // Le contact doit appartenir à ce patient (sinon 404)
    Optional<ContactUrgence> findByIdAndPatientId(Long id, Long patientId);

    // Utilisé à la suppression d'un patient
    void deleteByPatientId(Long patientId);
}
