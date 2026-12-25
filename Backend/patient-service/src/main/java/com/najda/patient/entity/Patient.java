package com.najda.patient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDate;

@Entity
@Table(name = "patients")
public class Patient {

    // Même valeur que User.id : fournie à la création, donc PAS de @GeneratedValue.
    @Id
    private Long id;

    @Column(nullable = false, length = 100)
    private String nom;

    @Column(nullable = false, length = 100)
    private String prenom;

    @Column(nullable = false)
    private LocalDate dateNaissance;      // colonne date_naissance (type DATE)

    @Column(nullable = false, length = 20)
    private String telephone;

    @Column(nullable = false)
    private String adresse;               // VARCHAR(255) par défaut

    // Constructeur vide obligatoire pour JPA (protected : on ne l'utilise pas nous-mêmes).
    protected Patient() {
    }

    public Patient(Long id, String nom, String prenom, LocalDate dateNaissance,
                   String telephone, String adresse) {
        this.id = id;
        this.nom = nom;
        this.prenom = prenom;
        this.dateNaissance = dateNaissance;
        this.telephone = telephone;
        this.adresse = adresse;
    }

    // Pas de setId : l'identifiant d'une fiche ne change jamais.
    public Long getId() { return id; }

    public String getNom() { return nom; }
    public void setNom(String nom) { this.nom = nom; }

    public String getPrenom() { return prenom; }
    public void setPrenom(String prenom) { this.prenom = prenom; }

    public LocalDate getDateNaissance() { return dateNaissance; }
    public void setDateNaissance(LocalDate dateNaissance) { this.dateNaissance = dateNaissance; }

    public String getTelephone() { return telephone; }
    public void setTelephone(String telephone) { this.telephone = telephone; }

    public String getAdresse() { return adresse; }
    public void setAdresse(String adresse) { this.adresse = adresse; }
}
