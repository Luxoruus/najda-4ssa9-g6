package com.najda.patient.dto;

import com.najda.patient.entity.ContactUrgence;

public record ContactUrgenceResponse(Long id, Long patientId, String nom, String telephone, String lien) {

    public static ContactUrgenceResponse from(ContactUrgence contact) {
        return new ContactUrgenceResponse(
                contact.getId(),
                contact.getPatient().getId(),
                contact.getNom(),
                contact.getTelephone(),
                contact.getLien()
        );
    }
}
