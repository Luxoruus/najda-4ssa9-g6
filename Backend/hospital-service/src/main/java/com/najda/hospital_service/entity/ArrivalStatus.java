package com.najda.hospital_service.entity;

/**
 * État d'une arrivée d'urgence attendue par l'hôpital.
 */
public enum ArrivalStatus {
    // Annoncée : l'hôpital est prévenu, l'ambulance n'est pas encore partie
    ANNOUNCED,
    // En route vers l'hôpital
    EN_ROUTE,
    // Patient arrivé à l'hôpital
    ARRIVED,
    // Arrivée annulée
    CANCELLED
}
