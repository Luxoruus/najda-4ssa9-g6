package com.najda.hospital_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Événement RabbitMQ déjà traité (table "processed_event").
 * Sert à ignorer un même événement reçu deux fois (idempotence).
 */
@Entity
@Table(name = "processed_event")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProcessedEvent {

    // Identifiant de l'événement fourni par l'émetteur (pas généré ici)
    @Id
    @Column(length = 64)
    private String eventId;

    // Date et heure du traitement
    @Column(nullable = false)
    private LocalDateTime processedAt;
}
