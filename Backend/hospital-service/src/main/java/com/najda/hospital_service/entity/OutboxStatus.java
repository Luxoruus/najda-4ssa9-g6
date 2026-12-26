package com.najda.hospital_service.entity;

/**
 * État d'un événement de l'outbox.
 */
public enum OutboxStatus {
    // Enregistré, en attente d'envoi vers RabbitMQ
    PENDING,
    // Envoyé à RabbitMQ
    PUBLISHED
}
