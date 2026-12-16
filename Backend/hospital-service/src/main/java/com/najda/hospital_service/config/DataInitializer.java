package com.najda.hospital_service.config;

import com.najda.hospital_service.entity.ArrivalStatus;
import com.najda.hospital_service.entity.BedAvailability;
import com.najda.hospital_service.entity.EmergencyArrival;
import com.najda.hospital_service.entity.Equipment;
import com.najda.hospital_service.entity.EquipmentStatus;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.entity.Specialty;
import com.najda.hospital_service.repository.BedAvailabilityRepository;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import com.najda.hospital_service.repository.EquipmentRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import com.najda.hospital_service.repository.SpecialtyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Insère les données de départ au démarrage de l'application.
 * Chaque table n'est remplie que si elle est vide (pas de doublons à chaque redémarrage),
 * et chaque table est traitée indépendamment des autres.
 */
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final HospitalRepository hospitalRepository;
    private final SpecialtyRepository specialtyRepository;
    private final BedAvailabilityRepository bedAvailabilityRepository;
    private final EquipmentRepository equipmentRepository;
    private final EmergencyArrivalRepository emergencyArrivalRepository;

    @Override
    public void run(String... args) {
        // L'ordre compte : les lits ont besoin des hôpitaux et des spécialités
        initHospitals();
        initSpecialties();
        initBeds();
        initEquipment();
        initArrivals();
    }

    // Les 4 hôpitaux de départ, si la table "hospitals" est vide
    private void initHospitals() {
        // Si la table contient déjà des données, on ne fait rien
        if (hospitalRepository.count() > 0) {
            return;
        }

        // Les 4 hôpitaux de départ, dans cet ordre (tous avec service d'urgences)
        List<Hospital> hospitals = List.of(
                new Hospital(null, "CHU Charles Nicolle", "Boulevard du 9 Avril, Tunis",
                        "+216 71 578 000", 36.7986, 10.1583, true),
                new Hospital(null, "CHU La Rabta (Cardiologie & Urgences)", "Jebbari, Tunis",
                        "+216 71 578 800", 36.8033, 10.1530, true),
                new Hospital(null, "CHU Mongi Slim", "Sidi Daoud, La Marsa",
                        "+216 71 764 322", 36.8825, 10.3125, true),
                new Hospital(null, "Centre de Traumatologie et des Grands Brûlés", "Ben Arous",
                        "+216 71 388 000", 36.7460, 10.2280, true)
        );

        // saveAll respecte l'ordre de la liste -> ids 1, 2, 3, 4 sur une table neuve
        hospitalRepository.saveAll(hospitals);
    }

    // Les spécialités de départ, si la table "specialties" est vide
    private void initSpecialties() {
        if (specialtyRepository.count() > 0) {
            return;
        }

        specialtyRepository.saveAll(List.of(
                new Specialty(null, "TRAUMA", "Traumatologie"),
                new Specialty(null, "CARDIOLOGY", "Cardiologie")
        ));
    }

    // Les lits de départ, si la table "bed_availabilities" est vide
    private void initBeds() {
        if (bedAvailabilityRepository.count() > 0) {
            return;
        }

        // Format : id de l'hôpital, code de spécialité, lits au total, lits disponibles
        addBeds(1L, "TRAUMA", 20, 8);
        addBeds(1L, "CARDIOLOGY", 15, 5);
        addBeds(2L, "CARDIOLOGY", 30, 12);
        addBeds(2L, "TRAUMA", 10, 3);
        addBeds(3L, "TRAUMA", 12, 4);
        addBeds(3L, "CARDIOLOGY", 10, 2);
        addBeds(4L, "TRAUMA", 40, 15);
    }

    // Les équipements de départ, si la table "equipments" est vide :
    // 3 équipements par hôpital (1 à 4), tous disponibles sauf le scanner de l'hôpital 2
    private void initEquipment() {
        if (equipmentRepository.count() > 0) {
            return;
        }

        for (long hospitalId = 1; hospitalId <= 4; hospitalId++) {
            addEquipment(hospitalId, "DEFIBRILLATOR", "Défibrillateur", EquipmentStatus.AVAILABLE);
            addEquipment(hospitalId, "SCANNER", "Scanner",
                    hospitalId == 2 ? EquipmentStatus.OUT_OF_SERVICE : EquipmentStatus.AVAILABLE);
            addEquipment(hospitalId, "VENTILATOR", "Respirateur", EquipmentStatus.AVAILABLE);
        }
    }

    // Les arrivées d'urgence de test, si la table "emergency_arrivals" est vide
    private void initArrivals() {
        if (emergencyArrivalRepository.count() > 0) {
            return;
        }

        // Hôpital 1 : chute détectée, ambulance identifiée, annoncée
        addArrival(1L, 101L, 1L, "123 TUN 4567", "Chute détectée", 8,
                ArrivalStatus.ANNOUNCED, null, null);
        // Hôpital 1 : douleur thoracique, en route, avec constantes et suspicion clinique
        addArrival(1L, 102L, 2L, null, "Douleur thoracique", 15,
                ArrivalStatus.EN_ROUTE, "FC 128, SpO2 91 %", "Suspicion d'infarctus");
        // Hôpital 3 : malaise, patient déjà arrivé
        addArrival(3L, 103L, 3L, null, "Malaise", 5,
                ArrivalStatus.ARRIVED, null, null);
    }

    // Crée une arrivée d'urgence. Si l'hôpital n'existe pas, l'arrivée est simplement ignorée.
    // createdAt et updatedAt sont remplis automatiquement (@PrePersist de l'entité).
    private void addArrival(Long hospitalId, Long incidentId, Long patientId, String plateNumber,
                            String reason, Integer etaMinutes, ArrivalStatus status,
                            String lastVitalSigns, String clinicalSuspicion) {
        hospitalRepository.findById(hospitalId).ifPresent(hospital -> {
            EmergencyArrival arrival = new EmergencyArrival();
            arrival.setHospital(hospital);
            arrival.setIncidentId(incidentId);
            arrival.setPatientId(patientId);
            arrival.setPlateNumber(plateNumber);
            arrival.setReason(reason);
            arrival.setEtaMinutes(etaMinutes);
            arrival.setStatus(status);
            arrival.setLastVitalSigns(lastVitalSigns);
            arrival.setClinicalSuspicion(clinicalSuspicion);
            emergencyArrivalRepository.save(arrival);
        });
    }

    // Crée un équipement. Si l'hôpital n'existe pas, l'équipement est simplement ignoré.
    private void addEquipment(Long hospitalId, String type, String name, EquipmentStatus status) {
        hospitalRepository.findById(hospitalId).ifPresent(hospital ->
                equipmentRepository.save(new Equipment(
                        null, hospital, type, name, status, LocalDateTime.now())));
    }

    // Crée une ligne de lits. Si l'hôpital ou la spécialité n'existe pas
    // (ex : hôpital supprimé entre-temps), la ligne est simplement ignorée.
    private void addBeds(Long hospitalId, String specialtyCode, int totalBeds, int availableBeds) {
        hospitalRepository.findById(hospitalId).ifPresent(hospital ->
                specialtyRepository.findByCode(specialtyCode).ifPresent(specialty ->
                        bedAvailabilityRepository.save(new BedAvailability(
                                null, hospital, specialty, totalBeds, availableBeds, LocalDateTime.now()))));
    }
}
