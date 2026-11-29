package com.najda.ambulancedispatch.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "dispatch_route")
@Getter
@Setter
@NoArgsConstructor
public class Route {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "dispatch_id", nullable = false)
    private Dispatch dispatch;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RouteLeg leg;

    @Column(nullable = false)
    private Double originLat;

    @Column(nullable = false)
    private Double originLng;

    @Column(nullable = false)
    private Double destinationLat;

    @Column(nullable = false)
    private Double destinationLng;

    @Column(nullable = false)
    private Double distanceKm;

    @Column(nullable = false)
    private Integer durationMinutes;

    @Column(nullable = false)
    private boolean currentLeg;

    public Route(RouteLeg leg, Double originLat, Double originLng,
                 Double destinationLat, Double destinationLng,
                 Double distanceKm, Integer durationMinutes, boolean currentLeg) {
        this.leg = leg;
        this.originLat = originLat;
        this.originLng = originLng;
        this.destinationLat = destinationLat;
        this.destinationLng = destinationLng;
        this.distanceKm = distanceKm;
        this.durationMinutes = durationMinutes;
        this.currentLeg = currentLeg;
    }
}
