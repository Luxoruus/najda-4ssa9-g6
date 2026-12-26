package com.najda.incident.entity;

import com.najda.incident.entity.enums.AlertSource;
import com.najda.incident.entity.enums.AlertStatus;
import com.najda.incident.entity.enums.Priority;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Detection recue de Health Monitoring, en attente de confirmation (30 s). */
@Entity
@Table(name = "alert")
@Getter
@Setter
@NoArgsConstructor
public class Alert {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** eventId recu de Health Monitoring (null pour une alerte creee autrement). */
    @Column(unique = true)
    private String sourceEventId;

    @Column(nullable = false)
    private Long patientId;

    private String deviceId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AlertSource source;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority severity;

    /** Ex. « SpO2 basse (88 %) ». */
    @Column(length = 500)
    private String details;

    private Double latitude;
    private Double longitude;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AlertStatus status = AlertStatus.PENDING;

    @Column(nullable = false)
    private Instant createdAt;

    /** createdAt + 30 s : apres cette date, l'alerte devient un incident. */
    @Column(nullable = false)
    private Instant expiresAt;

    /** Incident cree ou fusionne. */
    private Long incidentId;
}
