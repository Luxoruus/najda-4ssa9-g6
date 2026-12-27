package com.najda.incident.service;

import com.najda.incident.entity.ProcessedEvent;
import com.najda.incident.repository.ProcessedEventRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/** Un evenement peut arriver deux fois (republication apres une panne) : on ne le traite qu'une fois. */
@Service
@RequiredArgsConstructor
public class IdempotencyService {

    private final ProcessedEventRepository repository;

    /** @return true si l'evenement est nouveau (il est alors marque comme traite), false si doublon. */
    @Transactional(propagation = Propagation.MANDATORY)
    public boolean markProcessed(String eventId) {
        if (eventId == null || eventId.isBlank()) {
            return true;
        }
        if (repository.existsById(eventId)) {
            return false;
        }
        repository.save(new ProcessedEvent(eventId, Instant.now()));
        return true;
    }
}
