package com.najda.hospital_service.exception;

/**
 * Levée quand une ressource demandée n'existe pas -> transformée en 404 par le GlobalExceptionHandler.
 */
public class ResourceNotFoundException extends RuntimeException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
