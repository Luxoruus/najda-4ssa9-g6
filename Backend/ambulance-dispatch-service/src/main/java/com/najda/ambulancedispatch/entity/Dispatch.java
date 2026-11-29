package com.najda.ambulancedispatch.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Mission entity linking an Ambulance to the central Patient (patientId),
 * Incident (incidentId), and destination Hospital (hospitalId) without cross-DB FKs.
 */
@Entity
@Table(name = "dispatch")
@Getter
@Setter
@NoArgsConstructor
public class Dispatch {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Central reference to Patient Service. */
    @Column(name = "patient_id", nullable = false)
    private Long patientId;

    /** Reference to Emergency (Incident) Service. */
    @Column(name = "incident_id")
    private Long incidentId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "ambulance_id", nullable = false)
    private Ambulance ambulance;

    /** Reference to Hospital Service. */
    @Column(name = "hospital_id")
    private Long hospitalId;

    @Column(length = 150)
    private String hospitalName;

    private Double hospitalLat;

    private Double hospitalLng;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private DispatchStatus status = DispatchStatus.ASSIGNED;

    @Column(nullable = false)
    private Double pickupLat;

    @Column(nullable = false)
    private Double pickupLng;

    @Column(length = 250)
    private String patientAddress;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private SeverityLevel severity = SeverityLevel.HIGH;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private AmbulanceType requiredType = AmbulanceType.BASIC;

    @Column(length = 80)
    private String requiredSpecialty;

    @Column(length = 150)
    private String patientFullName;

    @Column(length = 40)
    private String patientPhone;

    @Column(length = 600)
    private String patientMedicalNotes;

    private Double distanceToPatientKm;

    private Integer etaToPatientMinutes;

    private Double distanceToHospitalKm;

    private Integer etaToHospitalMinutes;

    @Column(nullable = false)
    private Instant assignedAt;

    private Instant enRouteAt;

    private Instant onSiteAt;

    private Instant transportingAt;

    private Instant atHospitalAt;

    private Instant completedAt;

    private Instant cancelledAt;

    @Column(length = 300)
    private String cancelReason;

    @OneToMany(mappedBy = "dispatch", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Route> routes = new ArrayList<>();

    public void addRoute(Route route) {
        routes.add(route);
        route.setDispatch(this);
    }
}
