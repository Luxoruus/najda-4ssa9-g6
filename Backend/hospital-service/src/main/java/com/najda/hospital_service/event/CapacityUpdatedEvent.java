package com.najda.hospital_service.event;

import java.time.Instant;
import java.util.UUID;

/**
 * Événement publié sur "hospital.events" (clé "hospital.capacity.updated")
 * après chaque mise à jour réussie des lits d'un hôpital pour une spécialité.
 */
public record CapacityUpdatedEvent(
        String eventId,
        String eventType,
        Instant occurredAt,
        Long hospitalId,
        String hospitalName,
        String specialtyCode,
        int totalBeds,
        int availableBeds
) {

    public static final String ROUTING_KEY = "hospital.capacity.updated";
    public static final String EVENT_TYPE = "CapacityUpdated";

    // Crée l'événement avec un nouvel eventId (UUID) et la date courante
    public static CapacityUpdatedEvent of(Long hospitalId, String hospitalName, String specialtyCode,
                                          int totalBeds, int availableBeds) {
        return new CapacityUpdatedEvent(UUID.randomUUID().toString(), EVENT_TYPE, Instant.now(),
                hospitalId, hospitalName, specialtyCode, totalBeds, availableBeds);
    }
}
