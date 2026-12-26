package com.najda.patient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "dossiers_medicaux")
public class DossierMedical {

    // Même valeur que Patient.id : au plus un dossier par patient, donc PAS de @GeneratedValue.
    @Id
    private Long patientId;

    @Column(length = 3)
    private String groupeSanguin;      // A+, A-, B+, B-, AB+, AB-, O+, O-

    @Column(length = 1000)
    private String allergies;

    @Column(length = 2000)
    private String antecedents;

    @Column(length = 2000)
    private String traitements;

    // Constructeur vide obligatoire pour JPA.
    protected DossierMedical() {
    }

    public DossierMedical(Long patientId) {
        this.patientId = patientId;
    }

    public Long getPatientId() { return patientId; }

    public String getGroupeSanguin() { return groupeSanguin; }
    public void setGroupeSanguin(String groupeSanguin) { this.groupeSanguin = groupeSanguin; }

    public String getAllergies() { return allergies; }
    public void setAllergies(String allergies) { this.allergies = allergies; }

    public String getAntecedents() { return antecedents; }
    public void setAntecedents(String antecedents) { this.antecedents = antecedents; }

    public String getTraitements() { return traitements; }
    public void setTraitements(String traitements) { this.traitements = traitements; }
}
