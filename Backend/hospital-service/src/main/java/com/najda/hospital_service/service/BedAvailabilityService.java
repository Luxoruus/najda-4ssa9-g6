package com.najda.hospital_service.service;

import com.najda.hospital_service.dto.BedAvailabilityResponse;
import com.najda.hospital_service.dto.BedUpdateRequest;
import com.najda.hospital_service.entity.BedAvailability;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.entity.Specialty;
import com.najda.hospital_service.event.CapacityUpdatedEvent;
import com.najda.hospital_service.exception.BadRequestException;
import com.najda.hospital_service.exception.ConflictException;
import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.BedAvailabilityRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import com.najda.hospital_service.repository.SpecialtyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Logique métier de la disponibilité des lits par spécialité.
 */
@Service
@RequiredArgsConstructor // injection des repositories par le constructeur
public class BedAvailabilityService {

    private final BedAvailabilityRepository bedAvailabilityRepository;
    private final HospitalRepository hospitalRepository;
    private final SpecialtyRepository specialtyRepository;
    private final OutboxService outboxService;

    // Lits par spécialité d'un hôpital (404 si l'hôpital n'existe pas, liste vide s'il n'a aucun lit)
    @Transactional(readOnly = true)
    public List<BedAvailabilityResponse> findByHospital(Long hospitalId) {
        if (!hospitalRepository.existsById(hospitalId)) {
            throw new ResourceNotFoundException("Hôpital introuvable avec l'id " + hospitalId);
        }
        return bedAvailabilityRepository.findByHospitalIdOrderBySpecialtyCodeAsc(hospitalId)
                .stream()
                .map(BedAvailabilityResponse::fromEntity)
                .toList();
    }

    // Mise à jour (ou création) des lits d'un hôpital pour une spécialité
    @Transactional
    public BedAvailabilityResponse updateBeds(Long hospitalId, BedUpdateRequest request) {
        // 404 si l'hôpital ou la spécialité n'existe pas
        Hospital hospital = hospitalRepository.findById(hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException("Hôpital introuvable avec l'id " + hospitalId));

        // Les codes sont stockés en majuscules : " trauma " est accepté comme "TRAUMA"
        String code = request.specialtyCode().trim().toUpperCase(Locale.ROOT);
        Specialty specialty = specialtyRepository.findByCode(code)
                .orElseThrow(() -> new ResourceNotFoundException("Spécialité introuvable avec le code " + code));

        // Ligne existante, ou nouvelle ligne si l'hôpital n'a pas encore de lits pour cette spécialité
        BedAvailability bed = bedAvailabilityRepository
                .findByHospitalIdAndSpecialtyId(hospitalId, specialty.getId())
                .orElse(null);

        if (bed == null) {
            // Création : sans total, on ne peut pas créer la ligne -> 400
            if (request.totalBeds() == null) {
                throw new BadRequestException(
                        "Le nombre total de lits est obligatoire pour une spécialité sans lits enregistrés");
            }
            bed = new BedAvailability();
            bed.setHospital(hospital);
            bed.setSpecialty(specialty);
        }

        // totalBeds facultatif : s'il est absent, on garde la valeur actuelle
        int totalBeds = request.totalBeds() != null ? request.totalBeds() : bed.getTotalBeds();
        int availableBeds = request.availableBeds();

        // 409 : impossible d'avoir plus de lits disponibles que de lits au total
        if (availableBeds > totalBeds) {
            throw new ConflictException("Le nombre de lits disponibles (" + availableBeds
                    + ") dépasse le nombre total de lits (" + totalBeds + ")");
        }

        bed.setTotalBeds(totalBeds);
        bed.setAvailableBeds(availableBeds);
        bed.setUpdatedAt(LocalDateTime.now());
        BedAvailability saved = bedAvailabilityRepository.save(bed);

        // Événement CapacityUpdated écrit dans l'outbox, dans la même transaction que la mise à jour
        CapacityUpdatedEvent event = CapacityUpdatedEvent.of(hospital.getId(), hospital.getName(),
                specialty.getCode(), totalBeds, availableBeds);
        outboxService.enqueue(CapacityUpdatedEvent.ROUTING_KEY, event.eventId(), event);

        return BedAvailabilityResponse.fromEntity(saved);
    }
}
