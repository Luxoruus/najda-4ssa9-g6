package com.najda.incident.entity;

import com.najda.incident.entity.enums.IncidentStatus;
import com.najda.incident.entity.enums.Priority;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * Intervention d'urgence, de la creation a la cloture.
 * Les autres services sont references uniquement par identifiant (pas de cle etrangere entre bases).
 * Un seul incident actif par patient : index unique partiel dans schema.sql.
 */
@Entity
@Table(name = "incident")
@Getter
@Setter
@NoArgsConstructor
public class Incident {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long patientId;

    /** null si l'incident a ete cree a la main par l'operateur. */
    private Long alertId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private IncidentStatus status = IncidentStatus.OPEN;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    @Column(length = 500)
    private String reason;

    private Double latitude;
    private Double longitude;

    // Copie du dossier medical (Patient Service, via OpenFeign)
    @Column(length = 10)
    private String bloodType;
    @Column(length = 500)
    private String allergies;
    @Column(length = 1000)
    private String medicalNotes;
    /** false si Patient ne repondait pas a la creation. */
    private boolean medicalRecordAvailable;

    // Remplis par les evenements d'Ambulance & Dispatch / Live Tracking
    private Long ambulanceId;
    private Long hospitalId;
    private Integer etaMinutes;

    @Column(nullable = false)
    private Instant createdAt;
    private Instant updatedAt;
    private Instant closedAt;

    /** Verrou optimiste : evite que deux mises a jour simultanees s'ecrasent. */
    @Version
    private Long version;

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
        updatedAt = createdAt;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }
}
