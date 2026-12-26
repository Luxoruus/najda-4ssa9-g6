package com.najda.ambulancedispatch.config;

import com.najda.ambulancedispatch.entity.*;
import com.najda.ambulancedispatch.repository.AmbulanceRepository;
import com.najda.ambulancedispatch.repository.CrewRepository;
import com.najda.ambulancedispatch.repository.DispatchRepository;
import com.najda.ambulancedispatch.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

@Component
@ConditionalOnProperty(name = "najda.seed-data.enabled", havingValue = "true")
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final AmbulanceRepository ambulanceRepository;
    private final CrewRepository crewRepository;
    private final DispatchRepository dispatchRepository;

    @Override
    public void run(String... args) {
        if (ambulanceRepository.count() > 0) {
            return;
        }

        Instant now = Instant.now();
        Instant shiftEnd = now.plus(12, ChronoUnit.HOURS);

        Crew c1 = new Crew("Équipe Alpha Bab Saadoun", true, now, shiftEnd);
        c1.addMember(new CrewMember("Karim Trabelsi", CrewMemberRole.DRIVER, "+216 55 101 001", "driver-karim"));
        c1.addMember(new CrewMember("Dr. Salma Gharbi", CrewMemberRole.DOCTOR, "+216 55 101 002", "doctor-salma"));
        c1.addMember(new CrewMember("Youssef Ben Ali", CrewMemberRole.PARAMEDIC, "+216 55 101 003", "paramedic-youssef"));
        c1 = crewRepository.save(c1);

        Crew c2 = new Crew("Équipe Bravo Ariana", true, now, shiftEnd);
        c2.addMember(new CrewMember("Hichem Jaziri", CrewMemberRole.DRIVER, "+216 55 202 001", "driver-hichem"));
        c2.addMember(new CrewMember("Ines Ayari", CrewMemberRole.PARAMEDIC, "+216 55 202 002", "paramedic-ines"));
        c2 = crewRepository.save(c2);

        Crew c3 = new Crew("Équipe Charlie La Marsa", true, now, shiftEnd);
        c3.addMember(new CrewMember("Mehdi Khelifi", CrewMemberRole.DRIVER, "+216 55 303 001", "driver-mehdi"));
        c3.addMember(new CrewMember("Dr. Amira Bouazizi", CrewMemberRole.DOCTOR, "+216 55 303 002", "doctor-amira"));
        c3 = crewRepository.save(c3);

        Crew c4 = new Crew("Équipe Delta Ben Arous", true, now, shiftEnd);
        c4.addMember(new CrewMember("Sami Mansouri", CrewMemberRole.DRIVER, "+216 55 404 001", "driver-sami"));
        c4.addMember(new CrewMember("Nourhene Jebali", CrewMemberRole.PARAMEDIC, "+216 55 404 002", "paramedic-nourhene"));
        c4 = crewRepository.save(c4);

        Ambulance tun01 = new Ambulance("SAMU-TUN-01", AmbulanceType.MEDICALIZED, AmbulanceStatus.AVAILABLE,
                "Base Bab Saadoun", GeoUtils.toPoint(36.8065, 10.1580), now);
        tun01.setCrew(c1);
        tun01 = ambulanceRepository.save(tun01);

        Ambulance ari02 = new Ambulance("SAMU-ARI-02", AmbulanceType.BASIC, AmbulanceStatus.AVAILABLE,
                "Base Ariana Centre", GeoUtils.toPoint(36.8625, 10.1956), now);
        ari02.setCrew(c2);
        ambulanceRepository.save(ari02);

        Ambulance mar03 = new Ambulance("SAMU-MAR-03", AmbulanceType.MEDICALIZED, AmbulanceStatus.AVAILABLE,
                "Base La Marsa", GeoUtils.toPoint(36.8782, 10.3247), now);
        mar03.setCrew(c3);
        ambulanceRepository.save(mar03);

        Ambulance ben04 = new Ambulance("SAMU-BEN-04", AmbulanceType.BASIC, AmbulanceStatus.BUSY,
                "Base Ben Arous", GeoUtils.toPoint(36.7700, 10.2050), now);
        ben04.setCrew(c4);
        ben04 = ambulanceRepository.save(ben04);

        ambulanceRepository.save(new Ambulance("SAMU-MAN-05", AmbulanceType.BASIC, AmbulanceStatus.OFFLINE,
                "Base Manouba", GeoUtils.toPoint(36.8080, 10.0972), now));

        // Historical completed mission for Patient #1
        Dispatch completed = new Dispatch();
        completed.setPatientId(1L);
        completed.setIncidentId(1001L);
        completed.setAmbulance(tun01);
        completed.setHospitalId(1L);
        completed.setHospitalName("CHU Charles Nicolle");
        completed.setHospitalLat(36.7986);
        completed.setHospitalLng(10.1583);
        completed.setPickupLat(36.8190);
        completed.setPickupLng(10.1650);
        completed.setPatientAddress("22 Avenue Jugurtha, Mutuelleville, Tunis");
        completed.setSeverity(SeverityLevel.HIGH);
        completed.setRequiredType(AmbulanceType.MEDICALIZED);
        completed.setRequiredSpecialty("CARDIOLOGY");
        completed.setPatientFullName("Mongi Sghari");
        completed.setPatientPhone("+216 98 111 222");
        completed.setPatientMedicalNotes("Groupe: O+ | Allergies: Pénicilline");
        completed.setStatus(DispatchStatus.COMPLETED);
        completed.setDistanceToPatientKm(1.52);
        completed.setEtaToPatientMinutes(2);
        completed.setDistanceToHospitalKm(2.35);
        completed.setEtaToHospitalMinutes(3);
        completed.setAssignedAt(now.minus(3, ChronoUnit.HOURS));
        completed.setEnRouteAt(now.minus(178, ChronoUnit.MINUTES));
        completed.setOnSiteAt(now.minus(172, ChronoUnit.MINUTES));
        completed.setTransportingAt(now.minus(165, ChronoUnit.MINUTES));
        completed.setAtHospitalAt(now.minus(158, ChronoUnit.MINUTES));
        completed.setCompletedAt(now.minus(150, ChronoUnit.MINUTES));
        completed.addRoute(new Route(RouteLeg.TO_PATIENT, 36.8065, 10.1580, 36.8190, 10.1650, 1.52, 2, false));
        completed.addRoute(new Route(RouteLeg.TO_HOSPITAL, 36.8190, 10.1650, 36.7986, 10.1583, 2.35, 3, false));
        dispatchRepository.save(completed);

        // Active mission for Patient #2
        double distP2 = GeoUtils.distanceKm(36.7700, 10.2050, 36.7820, 10.1950);
        double distH2 = GeoUtils.distanceKm(36.7820, 10.1950, 36.7460, 10.2280);
        Dispatch active = new Dispatch();
        active.setPatientId(2L);
        active.setIncidentId(1002L);
        active.setAmbulance(ben04);
        active.setHospitalId(4L);
        active.setHospitalName("Centre de Traumatologie et des Grands Brûlés");
        active.setHospitalLat(36.7460);
        active.setHospitalLng(10.2280);
        active.setPickupLat(36.7820);
        active.setPickupLng(10.1950);
        active.setPatientAddress("Rue Ibn Khaldoun, El Mourouj");
        active.setSeverity(SeverityLevel.HIGH);
        active.setRequiredType(AmbulanceType.BASIC);
        active.setRequiredSpecialty("TRAUMATOLOGY");
        active.setPatientFullName("Fatma Belhaj");
        active.setPatientPhone("+216 97 333 444");
        active.setPatientMedicalNotes("Groupe: A+ | Antécédents: Ostéoporose");
        active.setStatus(DispatchStatus.EN_ROUTE);
        active.setDistanceToPatientKm(distP2);
        active.setEtaToPatientMinutes(GeoUtils.estimateEtaMinutes(distP2));
        active.setDistanceToHospitalKm(distH2);
        active.setEtaToHospitalMinutes(GeoUtils.estimateEtaMinutes(distH2));
        active.setAssignedAt(now.minus(4, ChronoUnit.MINUTES));
        active.setEnRouteAt(now.minus(3, ChronoUnit.MINUTES));
        active.addRoute(new Route(RouteLeg.TO_PATIENT, 36.7700, 10.2050, 36.7820, 10.1950,
                distP2, GeoUtils.estimateEtaMinutes(distP2), true));
        active.addRoute(new Route(RouteLeg.TO_HOSPITAL, 36.7820, 10.1950, 36.7460, 10.2280,
                distH2, GeoUtils.estimateEtaMinutes(distH2), false));
        dispatchRepository.save(active);
    }
}
