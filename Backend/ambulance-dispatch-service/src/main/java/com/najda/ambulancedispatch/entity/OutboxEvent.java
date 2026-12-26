package com.najda.ambulancedispatch.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "outbox_event")
@Getter
@Setter
@NoArgsConstructor
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 80)
    private String eventId;

    @Column(nullable = false, length = 80)
    private String eventType;

    @Column(nullable = false, length = 100)
    private String routingKey;

    private Long patientId;

    private Long dispatchId;

    private Long incidentId;

    @Column(nullable = false, length = 4000)
    private String payloadJson;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private PublishStatus publishStatus = PublishStatus.PENDING_PUBLISH;

    @Column(nullable = false)
    private Instant createdAt;

    public OutboxEvent(String eventId, String eventType, String routingKey,
                       Long patientId, Long dispatchId, Long incidentId,
                       String payloadJson, PublishStatus publishStatus, Instant createdAt) {
        this.eventId = eventId;
        this.eventType = eventType;
        this.routingKey = routingKey;
        this.patientId = patientId;
        this.dispatchId = dispatchId;
        this.incidentId = incidentId;
        this.payloadJson = payloadJson;
        this.publishStatus = publishStatus;
        this.createdAt = createdAt;
    }
}
