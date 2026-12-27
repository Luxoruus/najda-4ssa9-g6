package com.najda.patient.exception;

// Conflit avec l'état actuel des données (id ou email déjà pris...) -> 409 Conflict
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
