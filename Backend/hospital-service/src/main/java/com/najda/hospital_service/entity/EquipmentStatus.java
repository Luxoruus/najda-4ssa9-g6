package com.najda.hospital_service.entity;

/**
 * État d'un équipement médical.
 */
public enum EquipmentStatus {
    // Disponible pour un patient
    AVAILABLE,
    // En cours d'utilisation
    IN_USE,
    // Hors service (panne, maintenance)
    OUT_OF_SERVICE
}
