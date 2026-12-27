package com.najda.hospital_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Entité JPA représentant un hôpital (table "hospitals").
 */
@Entity
@Table(name = "hospitals")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Hospital {

    // Identifiant généré automatiquement par MySQL (AUTO_INCREMENT)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Nom de l'hôpital (obligatoire)
    @Column(nullable = false)
    private String name;

    private String address;

    private String phone;

    // Coordonnées GPS
    private double latitude;

    private double longitude;

    // Indique si l'hôpital dispose d'un service d'urgences
    private boolean emergencyService;
}
