package com.najda.hospital_service.repository;

import com.najda.hospital_service.entity.Specialty;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Accès aux données des spécialités.
 */
@Repository
public interface SpecialtyRepository extends JpaRepository<Specialty, Long> {

    // Recherche d'une spécialité par son code (ex : TRAUMA)
    Optional<Specialty> findByCode(String code);
}
