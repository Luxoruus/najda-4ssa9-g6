package com.najda.hospital_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Arrivée d'urgence attendue par un hôpital (table "emergency_arrivals").
 * Une seule arrivée par couple (hôpital, incident) grâce à la contrainte d'unicité.
 * incidentId, patientId, dispatchId et ambulanceId sont des identifiants d'autres
 * microservices : ce sont de simples nombres, pas des clés étrangères.
 */
@Entity
@Table(
        name = "emergency_arrivals",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_arrival_hospital_incident",
                columnNames = {"hospital_id", "incident_id"}
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EmergencyArrival {

    // Identifiant généré automatiquement par MySQL (AUTO_INCREMENT)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Hôpital de destination
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hospital_id", nullable = false)
    private Hospital hospital;

    // Incident à l'origine de l'arrivée (service des incidents)
    @Column(name = "incident_id", nullable = false)
    private Long incidentId;

    // Patient transporté (service des patients)
    @Column(nullable = false)
    private Long patientId;

    // Intervention / dispatch associé (facultatif)
    private Long dispatchId;

    // Ambulance qui transporte le patient (facultatif)
    private Long ambulanceId;

    // Immatriculation de l'ambulance (facultatif), ex : 123 TUN 4567
    private String plateNumber;

    // Motif de l'alerte, ex : "Chute détectée"
    @Column(nullable = false)
    private String reason;

    // Temps d'arrivée estimé en minutes (facultatif)
    private Integer etaMinutes;

    // État de l'arrivée, stocké en texte ("ANNOUNCED"...) et non en numéro
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ArrivalStatus status;

    // Dernières constantes vitales connues (facultatif), ex : "Pouls 128, SpO2 89 %"
    private String lastVitalSigns;

    // Suspicion clinique (facultatif), ex : "Suspicion d'infarctus"
    private String clinicalSuspicion;

    // Date et heure de création
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    // Date et heure de la dernière mise à jour
    @Column(nullable = false)
    private LocalDateTime updatedAt;

    // Avant le premier enregistrement : remplit les dates si elles ne sont pas déjà renseignées
    @PrePersist
    void onCreate() {
        LocalDateTime now = LocalDateTime.now();
        if (createdAt == null) {
            createdAt = now;
        }
        if (updatedAt == null) {
            updatedAt = now;
        }
    }
}
