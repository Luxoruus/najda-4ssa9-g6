package com.najda.notification.exception;

/** 403 : l'utilisateur est connecte mais n'a pas le droit d'acceder a ces donnees */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
