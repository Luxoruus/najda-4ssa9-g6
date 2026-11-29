package com.najda.ambulancedispatch.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "crew_member")
@Getter
@Setter
@NoArgsConstructor
public class CrewMember {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CrewMemberRole role;

    @Column(length = 30)
    private String phone;

    @Column(length = 100)
    private String keycloakUserId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "crew_id", nullable = false)
    private Crew crew;

    public CrewMember(String fullName, CrewMemberRole role, String phone, String keycloakUserId) {
        this.fullName = fullName;
        this.role = role;
        this.phone = phone;
        this.keycloakUserId = keycloakUserId;
    }
}
