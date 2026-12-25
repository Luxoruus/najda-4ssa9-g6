package com.najda.patient.repository;

import com.najda.patient.entity.Patient;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

// JpaRepository<Patient, Long> fournit déjà : save, findById, findAll, existsById, deleteById...
public interface PatientRepository extends JpaRepository<Patient, Long> {

    // Spring Data génère la requête à partir du nom de la méthode :
    // WHERE UPPER(nom) LIKE UPPER('%x%') OR UPPER(prenom) LIKE UPPER('%y%')
    List<Patient> findByNomContainingIgnoreCaseOrPrenomContainingIgnoreCase(String nom, String prenom);
}
