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
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Équipement médical d'un hôpital (table "equipments"), ex : défibrillateur, scanner.
 */
@Entity
@Table(name = "equipments")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Equipment {

    // Identifiant généré automatiquement par MySQL (AUTO_INCREMENT)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Hôpital auquel appartient l'équipement
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hospital_id", nullable = false)
    private Hospital hospital;

    // Type d'équipement en majuscules (ex : DEFIBRILLATOR, SCANNER, VENTILATOR)
    @Column(nullable = false)
    private String type;

    // Libellé lisible (ex : Scanner Siemens)
    private String name;

    // État de l'équipement, stocké en texte ("AVAILABLE"...) et non en numéro
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EquipmentStatus status;

    // Date et heure de la dernière mise à jour
    @Column(nullable = false)
    private LocalDateTime updatedAt;
}
