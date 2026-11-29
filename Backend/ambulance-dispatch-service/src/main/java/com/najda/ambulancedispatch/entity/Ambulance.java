package com.najda.ambulancedispatch.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.locationtech.jts.geom.Point;

import java.time.Instant;

@Entity
@Table(name = "ambulance")
@Getter
@Setter
@NoArgsConstructor
public class Ambulance {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plate_number", nullable = false, unique = true, length = 50)
    private String plateNumber;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AmbulanceType type = AmbulanceType.BASIC;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AmbulanceStatus status = AmbulanceStatus.AVAILABLE;

    @Column(name = "base_name", nullable = false, length = 120)
    private String baseName;

    @Column(columnDefinition = "geometry(Point,4326)")
    private Point location;

    @Column(name = "last_position_at")
    private Instant lastPositionAt;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "crew_id")
    private Crew crew;

    @Version
    private Long version;

    public Ambulance(String plateNumber, AmbulanceType type, AmbulanceStatus status,
                     String baseName, Point location, Instant lastPositionAt) {
        this.plateNumber = plateNumber;
        this.type = type;
        this.status = status;
        this.baseName = baseName;
        this.location = location;
        this.lastPositionAt = lastPositionAt != null ? lastPositionAt : Instant.now();
    }

    @PrePersist
    public void onCreate() {
        if (lastPositionAt == null) {
            lastPositionAt = Instant.now();
        }
    }
}
