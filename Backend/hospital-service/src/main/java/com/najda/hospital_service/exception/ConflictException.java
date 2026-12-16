package com.najda.hospital_service.exception;

/**
 * Levée quand la requête est valide mais incohérente avec l'état des données
 * (ex : plus de lits disponibles que de lits au total) -> transformée en 409 par le GlobalExceptionHandler.
 */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
