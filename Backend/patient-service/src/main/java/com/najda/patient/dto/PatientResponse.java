package com.najda.patient.dto;

import com.najda.patient.entity.Patient;

import java.time.LocalDate;

// Ce que l'API renvoie : on ne renvoie jamais l'entité JPA directement.
public record PatientResponse(
        Long id,
        String nom,
        String prenom,
        LocalDate dateNaissance,
        String telephone,
        String adresse
) {
    public static PatientResponse from(Patient patient) {
        return new PatientResponse(
                patient.getId(),
                patient.getNom(),
                patient.getPrenom(),
                patient.getDateNaissance(),
                patient.getTelephone(),
                patient.getAdresse()
        );
    }
}
