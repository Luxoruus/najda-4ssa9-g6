package com.najda.hospital_service.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Transmission d'un dossier médical à un hôpital avant l'arrivée du patient
 * (table "medical_record_transfers"). Chaque appel crée une nouvelle ligne.
 * Seule une référence au dossier est enregistrée, jamais son contenu.
 */
@Entity
@Table(name = "medical_record_transfers")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class MedicalRecordTransfer {

    // Identifiant généré automatiquement par MySQL (AUTO_INCREMENT)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Patient concerné (service des patients)
    @Column(nullable = false)
    private Long patientId;

    // Incident à l'origine de la transmission (service des incidents)
    @Column(nullable = false)
    private Long incidentId;

    // Hôpital destinataire : simple valeur, sans clé étrangère,
    // pour garder la trace de la transmission même si l'hôpital est supprimé
    @Column(nullable = false)
    private Long hospitalId;

    // Référence du dossier (pas son contenu)
    @Column(nullable = false)
    private String recordReference;

    // Date et heure de réception
    @Column(nullable = false, updatable = false)
    private LocalDateTime receivedAt;

    // État de la transmission, stocké en texte ("RECEIVED")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TransferStatus status;
}
