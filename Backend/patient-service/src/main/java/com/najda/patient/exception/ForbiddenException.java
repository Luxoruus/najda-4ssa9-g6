package com.najda.patient.exception;

// Accès à un autre patient que le sien -> 403 Forbidden (famille ou personne âgée)
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
