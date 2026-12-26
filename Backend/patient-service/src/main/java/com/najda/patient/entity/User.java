package com.najda.patient.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")   // "users" plutôt que "user", mot réservé dans plusieurs SGBD
public class User {

    // C'est User qui produit l'identifiant (AUTO_INCREMENT MySQL) ;
    // Patient le reprend ensuite tel quel.
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 150)
    private String email;

    @Column(nullable = false, length = 100)   // hash BCrypt (60 caractères), jamais le mot de passe en clair
    private String motDePasse;

    @Enumerated(EnumType.STRING)              // stocke "PATIENT" et non 0, 1, 2
    @Column(nullable = false, length = 20)
    private Role role;

    protected User() {
    }

    public User(String email, String motDePasse, Role role) {
        this.email = email;
        this.motDePasse = motDePasse;
        this.role = role;
    }

    public Long getId() { return id; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getMotDePasse() { return motDePasse; }
    public void setMotDePasse(String motDePasse) { this.motDePasse = motDePasse; }

    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
}
