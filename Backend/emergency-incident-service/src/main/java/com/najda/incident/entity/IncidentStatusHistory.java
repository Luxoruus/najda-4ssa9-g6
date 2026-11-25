package com.najda.incident.entity;

import com.najda.incident.entity.enums.IncidentStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/** Une ligne par changement de statut (tracabilite, temps de reponse moyen). */
@Entity
@Table(name = "incident_status_history", indexes = @Index(name = "idx_history_incident", columnList = "incidentId"))
@Getter
@Setter
@NoArgsConstructor
public class IncidentStatusHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long incidentId;

    @Enumerated(EnumType.STRING)
    @Column(length = 30)
    private IncidentStatus fromStatus;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private IncidentStatus toStatus;

    @Column(length = 500)
    private String reason;

    /** OPERATOR, SYSTEM ou le nom de l'evenement (ex. AmbulanceAssigned). */
    @Column(nullable = false, length = 60)
    private String changedBy;

    @Column(nullable = false)
    private Instant changedAt;
}
