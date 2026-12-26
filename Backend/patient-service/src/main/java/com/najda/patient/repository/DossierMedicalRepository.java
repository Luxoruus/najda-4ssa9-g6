package com.najda.patient.repository;

import com.najda.patient.entity.DossierMedical;
import org.springframework.data.jpa.repository.JpaRepository;

// La clé du dossier est l'id du patient.
public interface DossierMedicalRepository extends JpaRepository<DossierMedical, Long> {
}
