package com.najda.incident.entity;

import com.najda.incident.entity.enums.OutboxStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Pattern outbox : l'evenement est enregistre dans la meme transaction que l'incident,
 * puis publie sur RabbitMQ par OutboxRelay. Si RabbitMQ est arrete, rien n'est perdu.
 */
@Entity
@Table(name = "outbox_event", indexes = @Index(name = "idx_outbox_status", columnList = "status, createdAt"))
@Getter
@Setter
@NoArgsConstructor
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 36)
    private String eventId;

    /** IncidentCreated, IncidentCancelled, IncidentClosed. */
    @Column(nullable = false, length = 50)
    private String eventType;

    @Column(nullable = false, length = 100)
    private String routingKey;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private OutboxStatus status = OutboxStatus.PENDING;

    @Column(nullable = false)
    private Instant createdAt;
}
