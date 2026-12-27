package com.najda.healthmonitoring.client;

/** Champs utiles de la réponse du Patient Service (les autres champs sont ignorés) */
public record PatientSummary(Long id, String nom, String prenom) {
}
