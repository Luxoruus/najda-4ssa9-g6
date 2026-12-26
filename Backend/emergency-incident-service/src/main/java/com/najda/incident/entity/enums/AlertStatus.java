package com.najda.incident.entity.enums;

public enum AlertStatus {
    /** En attente : la personne a 30 secondes pour repondre « je vais bien ». */
    PENDING,
    /** Confirmee (automatiquement, par SOS ou par l'operateur) : un incident a ete cree. */
    CONFIRMED,
    /** Fausse alerte annulee. */
    CANCELLED,
    /** Le patient avait deja un incident actif : l'alerte y est rattachee. */
    MERGED
}
