package com.najda.hospital_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Événement à publier sur RabbitMQ (table "outbox_event"), pattern outbox :
 * la ligne est écrite dans la même transaction que la mise à jour métier,
 * puis un relais planifié l'envoie à RabbitMQ.
 */
@Entity
@Table(name = "outbox_event")
@Getter
@Setter
@NoArgsConstructor
public class OutboxEvent {

    // Identifiant technique (ordre de création)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Identifiant de l'événement (UUID), aussi présent dans le payload
    @Column(nullable = false, unique = true, length = 64)
    private String eventId;

    // Clé de routage sur l'exchange hospital.events (ex : hospital.capacity.updated)
    @Column(nullable = false)
    private String routingKey;

    // Contenu JSON du message, déjà sérialisé
    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    // PENDING tant que l'envoi n'a pas réussi, puis PUBLISHED
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private OutboxStatus status;

    // Date et heure d'écriture dans l'outbox
    @Column(nullable = false)
    private LocalDateTime createdAt;

    // Date et heure de l'envoi réussi (null tant que PENDING)
    private LocalDateTime publishedAt;

    // Nombre de tentatives d'envoi
    @Column(nullable = false)
    private int attempts;
}
