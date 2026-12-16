package com.najda.hospital_service.service;

import com.najda.hospital_service.dto.ArrivalStatusRequest;
import com.najda.hospital_service.dto.EmergencyArrivalResponse;
import com.najda.hospital_service.entity.ArrivalStatus;
import com.najda.hospital_service.entity.EmergencyArrival;
import com.najda.hospital_service.exception.BadRequestException;
import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Logique métier du tableau des arrivées d'urgence d'un hôpital.
 */
@Service
@RequiredArgsConstructor // injection des repositories par le constructeur
public class EmergencyArrivalService {

    // Ordre du tableau : ETA croissante (sans ETA en dernier), puis la plus ancienne en premier,
    // puis l'id pour avoir un ordre toujours identique
    private static final Comparator<EmergencyArrival> BOARD_ORDER = Comparator
            .comparing(EmergencyArrival::getEtaMinutes, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(EmergencyArrival::getCreatedAt, Comparator.nullsLast(Comparator.naturalOrder()))
            .thenComparing(EmergencyArrival::getId);

    private final EmergencyArrivalRepository emergencyArrivalRepository;
    private final HospitalRepository hospitalRepository;

    // Arrivées d'un hôpital, avec filtre facultatif sur l'état.
    // 400 si le filtre est inconnu, 404 si l'hôpital n'existe pas.
    @Transactional(readOnly = true)
    public List<EmergencyArrivalResponse> findByHospital(Long hospitalId, String status) {
        // Le filtre est vérifié avant tout accès aux données (null = pas de filtre)
        ArrivalStatus filter = (status == null) ? null : parseStatus(status);

        checkHospitalExists(hospitalId);

        List<EmergencyArrival> arrivals = (filter == null)
                ? emergencyArrivalRepository.findByHospitalId(hospitalId)
                : emergencyArrivalRepository.findByHospitalIdAndStatus(hospitalId, filter);

        return arrivals.stream()
                .sorted(BOARD_ORDER)
                .map(EmergencyArrivalResponse::fromEntity)
                .toList();
    }

    // Changement d'état d'une arrivée (aucune règle de transition : tous les passages sont permis)
    @Transactional
    public EmergencyArrivalResponse updateStatus(Long hospitalId, Long arrivalId, ArrivalStatusRequest request) {
        // 400 si le statut est inconnu (vérifié avant de chercher en base)
        ArrivalStatus status = parseStatus(request.status());

        // 404 si l'hôpital n'existe pas
        checkHospitalExists(hospitalId);

        // 404 si l'arrivée n'existe pas ou concerne un autre hôpital
        EmergencyArrival arrival = emergencyArrivalRepository.findByIdAndHospitalId(arrivalId, hospitalId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Arrivée introuvable avec l'id " + arrivalId + " pour l'hôpital " + hospitalId));

        arrival.setStatus(status);
        arrival.setUpdatedAt(LocalDateTime.now());
        return EmergencyArrivalResponse.fromEntity(emergencyArrivalRepository.save(arrival));
    }

    // --- Méthodes utilitaires ---

    private void checkHospitalExists(Long hospitalId) {
        if (!hospitalRepository.existsById(hospitalId)) {
            throw new ResourceNotFoundException("Hôpital introuvable avec l'id " + hospitalId);
        }
    }

    // Convertit le texte reçu en ArrivalStatus ("en_route" est accepté comme "EN_ROUTE").
    // 400 avec la liste des valeurs autorisées si la valeur est inconnue.
    private ArrivalStatus parseStatus(String value) {
        try {
            return ArrivalStatus.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException("Statut inconnu : '" + value + "'. Valeurs autorisées : "
                    + Arrays.toString(ArrivalStatus.values()));
        }
    }
}
