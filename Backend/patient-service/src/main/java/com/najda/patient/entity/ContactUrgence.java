package com.najda.patient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

@Entity
@Table(name = "contacts_urgence")
public class ContactUrgence {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Un patient peut avoir plusieurs contacts d'urgence : clé étrangère patient_id vers patients.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 20)
    private String telephone;

    @Column(nullable = false, length = 50)
    private String lien;               // Fils, Fille, Épouse, Voisin...

    // Constructeur vide obligatoire pour JPA.
    protected ContactUrgence() {
    }

    public ContactUrgence(Patient patient, String nom, String telephone, String lien) {
        this.patient = patient;
        this.nom = nom;
        this.telephone = telephone;
        this.lien = lien;
    }

    public Long getId() { return id; }

    public Patient getPatient() { return patient; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public String getLien() { return lien; }
    public void setLien(String lien) { this.lien = lien; }
}
