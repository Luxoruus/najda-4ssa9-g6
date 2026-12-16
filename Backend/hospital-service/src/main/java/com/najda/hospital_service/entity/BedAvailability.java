package com.najda.hospital_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Disponibilité des lits d'un hôpital pour une spécialité (table "bed_availabilities").
 * Une seule ligne par couple (hôpital, spécialité) grâce à la contrainte d'unicité.
 */
@Entity
@Table(
        name = "bed_availabilities",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_bed_hospital_specialty",
                columnNames = {"hospital_id", "specialty_id"}
        )
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class BedAvailability {

    // Identifiant généré automatiquement par MySQL (AUTO_INCREMENT)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Hôpital concerné (plusieurs lignes de lits pour un même hôpital)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hospital_id", nullable = false)
    private Hospital hospital;

    // Spécialité concernée
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "specialty_id", nullable = false)
    private Specialty specialty;

    // Nombre total de lits du service
    @Column(nullable = false)
    private int totalBeds;

    // Nombre de lits libres (toujours <= totalBeds)
    @Column(nullable = false)
    private int availableBeds;

    // Date et heure de la dernière mise à jour
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
