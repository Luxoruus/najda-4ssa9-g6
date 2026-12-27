package com.najda.ambulancedispatch.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "crew")
@Getter
@Setter
@NoArgsConstructor
public class Crew {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false)
    private boolean active = true;

    private Instant shiftStart;

    private Instant shiftEnd;

    @OneToOne(mappedBy = "crew", fetch = FetchType.LAZY)
    private Ambulance ambulance;

    @OneToMany(mappedBy = "crew", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<CrewMember> members = new ArrayList<>();

    public Crew(String name, boolean active, Instant shiftStart, Instant shiftEnd) {
        this.name = name;
        this.active = active;
        this.shiftStart = shiftStart;
        this.shiftEnd = shiftEnd;
    }

    public void addMember(CrewMember member) {
        members.add(member);
        member.setCrew(this);
    }

    public void removeMember(CrewMember member) {
        members.remove(member);
        member.setCrew(null);
    }

    public void clearMembers() {
        for (CrewMember m : new ArrayList<>(members)) {
            removeMember(m);
        }
    }
}
