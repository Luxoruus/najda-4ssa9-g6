package com.najda.ambulancedispatch.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Tracks IncidentCreated events when NoAmbulanceAvailable occurs so they are retried
 * every 30 seconds up to 5 attempts (Dossier 6.5).
 */
@Entity
@Table(name = "pending_incident_retry")
@Getter
@Setter
@NoArgsConstructor
public class PendingIncidentRetry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long patientId;

    private Long incidentId;

    @Column(nullable = false)
    private Double pickupLat;

    @Column(nullable = false)
    private Double pickupLng;

    @Column(length = 250)
    private String patientAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SeverityLevel severity = SeverityLevel.HIGH;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private AmbulanceType requiredType;

    @Column(length = 80)
    private String requiredSpecialty;

    @Column(nullable = false)
    private int attempts = 0;

    @Column(nullable = false)
    private boolean resolved = false;

    @Column(nullable = false)
    private Instant nextRetryAt;

    @Column(nullable = false)
    private Instant createdAt;
}
