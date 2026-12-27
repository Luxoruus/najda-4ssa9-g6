package com.najda.hospital_service.exception;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * Format JSON commun à toutes les réponses d'erreur.
 *
 * @param timestamp date et heure de l'erreur
 * @param status    code HTTP (400, 404, 503...)
 * @param error     libellé du code HTTP
 * @param message   message lisible
 * @param path      URL appelée
 * @param errors    détail par champ (uniquement pour les erreurs de validation, sinon null)
 */
public record ErrorResponse(
        LocalDateTime timestamp,
        int status,
        String error,
        String message,
        String path,
        Map<String, String> errors
) {
}
