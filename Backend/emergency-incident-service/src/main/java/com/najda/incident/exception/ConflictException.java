package com.najda.incident.exception;

/** Action incompatible avec l'etat actuel (transition interdite, alerte deja traitee) : 409 Conflict. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
