package com.najda.hospital_service.service;

import com.najda.hospital_service.dto.HospitalRequest;
import com.najda.hospital_service.dto.HospitalResponse;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.HospitalRepository;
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
        hospitalRepository.deleteById(id);
    }

    // --- Méthodes utilitaires ---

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
