package com.najda.healthmonitoring.exception;

/** 403 : l'utilisateur est connecté mais n'a pas le droit d'accéder à ces données */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
