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
 * Entité JPA représentant une spécialité médicale (table "specialties"), ex : TRAUMA, CARDIOLOGY.
 */
@Entity
@Table(name = "specialties")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Specialty {

    // Identifiant généré automatiquement par MySQL (AUTO_INCREMENT)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Code court et unique de la spécialité, en majuscules (ex : TRAUMA)
    @Column(nullable = false, unique = true)
    private String code;

    // Libellé lisible (ex : Traumatologie)
    @Column(nullable = false)
    private String name;
}
