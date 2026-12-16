package com.najda.hospital_service.service;

import com.najda.hospital_service.dto.HospitalRequest;
import com.najda.hospital_service.dto.HospitalResponse;
import com.najda.hospital_service.dto.NearestHospitalResponse;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.exception.BadRequestException;
import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.BedAvailabilityRepository;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import com.najda.hospital_service.repository.EquipmentRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import com.najda.hospital_service.util.DistanceCalculator;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Logique métier du CRUD des hôpitaux.
 */
@Service
@RequiredArgsConstructor // injection du repository par le constructeur
public class HospitalService {

    private final HospitalRepository hospitalRepository;
    private final BedAvailabilityRepository bedAvailabilityRepository;
    private final EquipmentRepository equipmentRepository;
    private final EmergencyArrivalRepository emergencyArrivalRepository;

    // Liste de tous les hôpitaux
    @Transactional(readOnly = true)
    public List<HospitalResponse> findAll() {
        return hospitalRepository.findAll()
                .stream()
                .map(HospitalResponse::fromEntity)
                .toList();
    }

    // Un hôpital par son id (404 s'il n'existe pas)
    @Transactional(readOnly = true)
    public HospitalResponse findById(Long id) {
        return HospitalResponse.fromEntity(getHospitalOrThrow(id));
    }

    // Création d'un hôpital
    @Transactional
    public HospitalResponse create(HospitalRequest request) {
        Hospital hospital = new Hospital();
        copyRequestToEntity(request, hospital);
        return HospitalResponse.fromEntity(hospitalRepository.save(hospital));
    }

    // Modification complète d'un hôpital existant (404 s'il n'existe pas)
    @Transactional
    public HospitalResponse update(Long id, HospitalRequest request) {
        Hospital hospital = getHospitalOrThrow(id);
        copyRequestToEntity(request, hospital);
        return HospitalResponse.fromEntity(hospitalRepository.save(hospital));
    }

    // Suppression d'un hôpital (404 s'il n'existe pas)
    @Transactional
    public void delete(Long id) {
        if (!hospitalRepository.existsById(id)) {
            throw new ResourceNotFoundException("Hôpital introuvable avec l'id " + id);
        }
        // On supprime d'abord ses lits, ses équipements et ses arrivées,
        // sinon les clés étrangères bloquent la suppression
        bedAvailabilityRepository.deleteByHospitalId(id);
        equipmentRepository.deleteByHospitalId(id);
        emergencyArrivalRepository.deleteByHospitalId(id);
        hospitalRepository.deleteById(id);
    }

    // Hôpital avec urgences le plus proche du point (lat, lng).
    // Le paramètre specialty est ignoré pour l'instant (filtre ajouté à l'étape suivante).
    @Transactional(readOnly = true)
    public NearestHospitalResponse findNearest(Double lat, Double lng, String specialty) {
        validateCoordinates(lat, lng);

        Hospital nearest = null;
        double minDistance = Double.MAX_VALUE;

        // On parcourt les hôpitaux avec urgences et on garde celui à la plus petite distance
        for (Hospital hospital : hospitalRepository.findByEmergencyServiceTrue()) {
            double distance = DistanceCalculator.haversineKm(
                    lat, lng, hospital.getLatitude(), hospital.getLongitude());
            if (distance < minDistance) {
                minDistance = distance;
                nearest = hospital;
            }
        }

        if (nearest == null) {
            throw new ResourceNotFoundException("Aucun hôpital disposant d'un service d'urgences");
        }
        return NearestHospitalResponse.fromEntity(nearest, minDistance);
    }

    // --- Méthodes utilitaires ---

    // 400 si la latitude n'est pas dans [-90, 90] ou la longitude dans [-180, 180].
    // L'écriture "!(x >= min && x <= max)" rejette aussi NaN (ex : ?lat=NaN).
    private void validateCoordinates(Double lat, Double lng) {
        if (lat == null || !(lat >= -90 && lat <= 90)) {
            throw new BadRequestException("La latitude doit être comprise entre -90 et 90");
        }
        if (lng == null || !(lng >= -180 && lng <= 180)) {
            throw new BadRequestException("La longitude doit être comprise entre -180 et 180");
        }
    }

    private Hospital getHospitalOrThrow(Long id) {
        return hospitalRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Hôpital introuvable avec l'id " + id));
    }

    // Recopie les champs du DTO de requête dans l'entité
    private void copyRequestToEntity(HospitalRequest request, Hospital hospital) {
        hospital.setName(request.name());
        hospital.setAddress(request.address());
        hospital.setPhone(request.phone());
        hospital.setLatitude(request.latitude());
        hospital.setLongitude(request.longitude());
        hospital.setEmergencyService(request.emergencyService());
    }
}
