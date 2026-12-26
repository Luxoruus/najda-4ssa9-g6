package com.najda.incident.entity.enums;

/**
 * Cycle de vie d'un incident. Les transitions autorisees sont codees ici, a un seul endroit :
 * une transition interdite renvoie 409 Conflict.
 *
 * OPEN --AmbulanceAssigned--> DISPATCHED --AmbulanceOnSite--> ON_SITE --PatientTransportStarted--> TRANSPORTING
 *      --PatientDelivered--> AT_HOSPITAL --close--> CLOSED
 * OPEN --(60 s sans ambulance / NoAmbulanceAvailable)--> WAITING_AMBULANCE --AmbulanceAssigned--> DISPATCHED
 * Annulation possible depuis OPEN, WAITING_AMBULANCE, DISPATCHED.
 */
public enum IncidentStatus {
    OPEN,
    WAITING_AMBULANCE,
    DISPATCHED,
    ON_SITE,
    TRANSPORTING,
    AT_HOSPITAL,
    CLOSED,
    CANCELLED;

    public boolean canMoveTo(IncidentStatus next) {
        return switch (this) {
            case OPEN -> next == DISPATCHED || next == WAITING_AMBULANCE || next == CANCELLED;
            case WAITING_AMBULANCE -> next == DISPATCHED || next == CANCELLED;
            case DISPATCHED -> next == ON_SITE || next == CANCELLED;
            case ON_SITE -> next == TRANSPORTING || next == CLOSED;
            case TRANSPORTING -> next == AT_HOSPITAL;
            case AT_HOSPITAL -> next == CLOSED;
            case CLOSED, CANCELLED -> false;
        };
    }

    /** Un incident actif empeche d'en creer un deuxieme pour le meme patient. */
    public boolean isActive() {
        return this != CLOSED && this != CANCELLED;
    }
}
