package com.najda.hospital_service.service;

import com.najda.hospital_service.entity.ProcessedEvent;
import com.najda.hospital_service.repository.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Idempotence des événements RabbitMQ : un même eventId n'est traité qu'une fois.
 */
@Service
@RequiredArgsConstructor
public class ProcessedEventService {

    private final ProcessedEventRepository processedEventRepository;

    // Enregistre l'événement comme traité.
    // Renvoie false s'il l'était déjà (il faut alors l'ignorer), true sinon.
    // Un eventId null est accepté sans contrôle (renvoie true).
    // Propagation par défaut (REQUIRED) : s'exécute dans la transaction du traitement,
    // donc si le traitement échoue, l'enregistrement est annulé lui aussi.
    @Transactional
    public boolean markProcessed(String eventId) {
        if (eventId == null) {
            return true;
        }
        if (processedEventRepository.existsById(eventId)) {
            return false;
        }
        processedEventRepository.save(new ProcessedEvent(eventId, LocalDateTime.now()));
        return true;
    }
}
