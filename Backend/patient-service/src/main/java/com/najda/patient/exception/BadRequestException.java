package com.najda.patient.exception;

// Requête refusée par une règle métier (paramètre vide, mauvais rôle...) -> 400 Bad Request
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}
