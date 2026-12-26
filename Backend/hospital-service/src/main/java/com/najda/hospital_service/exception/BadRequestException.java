package com.najda.hospital_service.exception;

/**
 * Levée quand un paramètre de la requête est invalide (ex : latitude hors limites)
 * -> transformée en 400 par le GlobalExceptionHandler.
 */
public class BadRequestException extends RuntimeException {

    public BadRequestException(String message) {
        super(message);
    }
}
