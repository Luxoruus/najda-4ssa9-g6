package com.najda.ambulancedispatch.client;

import com.najda.ambulancedispatch.client.dto.MedicalRecordExternalDto;
import com.najda.ambulancedispatch.client.dto.NearestHospitalResponse;
import com.najda.ambulancedispatch.client.dto.PatientExternalDto;
import com.najda.ambulancedispatch.util.GeoUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Synchronous OpenFeign integration toward Hospital Service and Patient Service,
 * with fallback caching last recommended hospital for the zone (Dossier 4.7).
 */
@Service
public class ExternalIntegrationService {

    private static final Logger log = LoggerFactory.getLogger(ExternalIntegrationService.class);

    private static final List<NearestHospitalResponse> FALLBACK_HOSPITALS = List.of(
            new NearestHospitalResponse(1L, "CHU Charles Nicolle", "Boulevard du 9 Avril, Tunis", "+216 71 578 000", 36.7986, 10.1583, true),
            new NearestHospitalResponse(2L, "CHU La Rabta (Cardiologie & Urgences)", "Jebbari, Tunis", "+216 71 578 800", 36.8033, 10.1530, true),
            new NearestHospitalResponse(3L, "CHU Mongi Slim", "Sidi Daoud, La Marsa", "+216 71 764 322", 36.8825, 10.3125, true),
            new NearestHospitalResponse(4L, "Centre de Traumatologie et des Grands Brûlés", "Ben Arous", "+216 71 388 000", 36.7460, 10.2280, true)
    );

    private final PatientClient patientClient;
    private final HospitalClient hospitalClient;
    private final boolean feignEnabled;
    private final AtomicReference<NearestHospitalResponse> lastRecommendedHospital = new AtomicReference<>();

    public ExternalIntegrationService(
            PatientClient patientClient,
            HospitalClient hospitalClient,
            @Value("${najda.integrations.feign-enabled:true}") boolean feignEnabled) {
        this.patientClient = patientClient;
        this.hospitalClient = hospitalClient;
        this.feignEnabled = feignEnabled;
    }

    public record ResolvedPatient(
            Long patientId,
            String fullName,
            String phone,
            String medicalNotes
    ) {}

    public record ResolvedHospital(
            Long hospitalId,
            String hospitalName,
            Double latitude,
            Double longitude
    ) {}

    public ResolvedPatient resolvePatient(Long patientId) {
        String fullName = "Patient #" + patientId;
        String phone = null;
        String medicalNotes = "Dossier médical non disponible (fallback)";

        if (!feignEnabled) {
            return new ResolvedPatient(patientId, fullName, null, medicalNotes);
        }

        try {
            PatientExternalDto patient = patientClient.getPatientById(patientId);
            if (patient != null) {
                String prenom = patient.prenom() != null ? patient.prenom().trim() : "";
                String nom = patient.nom() != null ? patient.nom().trim() : "";
                String combined = (prenom + " " + nom).trim();
                if (!combined.isEmpty()) {
                    fullName = combined;
                }
                phone = patient.telephone();
            }
        } catch (Exception ex) {
            log.debug("Patient Service unreachable for patientId={}: {}", patientId, ex.getMessage());
        }

        try {
            MedicalRecordExternalDto record = patientClient.getMedicalRecord(patientId);
            if (record != null) {
                medicalNotes = formatMedicalNotes(record);
            }
        } catch (Exception ex) {
            log.debug("Medical record unavailable for patientId={}: {}", patientId, ex.getMessage());
        }

        return new ResolvedPatient(patientId, fullName, phone, medicalNotes);
    }

    public ResolvedHospital resolveHospital(Long preferredHospitalId, double lat, double lng, String specialty) {
        Long normalizedHospitalId = (preferredHospitalId != null && preferredHospitalId > 0) ? preferredHospitalId : null;
        if (!feignEnabled) {
            NearestHospitalResponse h = findInFallback(normalizedHospitalId, lat, lng, specialty);
            return new ResolvedHospital(h.id(), h.name(), h.latitude(), h.longitude());
        }

        if (normalizedHospitalId != null) {
            try {
                NearestHospitalResponse remote = hospitalClient.getHospitalById(normalizedHospitalId);
                if (remote != null && remote.latitude() != null && remote.longitude() != null) {
                    lastRecommendedHospital.set(remote);
                    return new ResolvedHospital(remote.id(), remote.name(), remote.latitude(), remote.longitude());
                }
            } catch (Exception ex) {
                log.debug("Hospital Service unreachable for hospitalId={}, trying nearest/list", normalizedHospitalId);
            }
        }

        try {
            NearestHospitalResponse nearest = hospitalClient.nearest(lat, lng, specialty);
            if (nearest != null && nearest.latitude() != null && nearest.longitude() != null) {
                lastRecommendedHospital.set(nearest);
                return new ResolvedHospital(nearest.id(), nearest.name(), nearest.latitude(), nearest.longitude());
            }
        } catch (Exception ex) {
            log.debug("Hospital /nearest indisponible ({}), repli sur GET /api/hospitals", ex.getMessage());
        }

        try {
            List<NearestHospitalResponse> allHospitals = hospitalClient.getAllHospitals();
            if (allHospitals != null && !allHospitals.isEmpty()) {
                List<NearestHospitalResponse> withCoords = allHospitals.stream()
                        .filter(h -> h != null && h.latitude() != null && h.longitude() != null)
                        .toList();
                List<NearestHospitalResponse> emergencyOnly = withCoords.stream()
                        .filter(NearestHospitalResponse::emergencyService)
                        .toList();
                List<NearestHospitalResponse> candidates = emergencyOnly.isEmpty() ? withCoords : emergencyOnly;
                Optional<NearestHospitalResponse> closest = candidates.stream()
                        .min(Comparator.comparingDouble(h -> GeoUtils.distanceKm(lat, lng, h.latitude(), h.longitude())));
                if (closest.isPresent()) {
                    NearestHospitalResponse chosen = closest.get();
                    lastRecommendedHospital.set(chosen);
                    return new ResolvedHospital(chosen.id(), chosen.name(), chosen.latitude(), chosen.longitude());
                }
            }
        } catch (Exception ex) {
            log.warn("Hospital Service indisponible, utilisation du fallback: {}", ex.getMessage());
        }

        // Dossier 4.7 fallback: last recommended hospital or closest Greater Tunis CHU
        NearestHospitalResponse cached = lastRecommendedHospital.get();
        NearestHospitalResponse fallback = (normalizedHospitalId == null && cached != null)
                ? cached
                : findInFallback(normalizedHospitalId, lat, lng, specialty);
        return new ResolvedHospital(fallback.id(), fallback.name(), fallback.latitude(), fallback.longitude());
    }

    private NearestHospitalResponse findInFallback(Long preferredHospitalId, double lat, double lng, String specialty) {
        if (preferredHospitalId != null) {
            return FALLBACK_HOSPITALS.stream()
                    .filter(h -> h.id().equals(preferredHospitalId))
                    .findFirst()
                    .orElseGet(() -> selectFallbackBySpecialtyOrDistance(lat, lng, specialty));
        }
        return selectFallbackBySpecialtyOrDistance(lat, lng, specialty);
    }

    private NearestHospitalResponse selectFallbackBySpecialtyOrDistance(double lat, double lng, String specialty) {
        if (specialty != null) {
            String norm = specialty.trim().toUpperCase();
            if (norm.contains("TRAUMA") || norm.contains("FALL") || norm.contains("CHUTE")) {
                return FALLBACK_HOSPITALS.get(3);
            }
            if (norm.contains("CARDIO")) {
                return FALLBACK_HOSPITALS.get(1);
            }
        }
        return FALLBACK_HOSPITALS.stream()
                .min(Comparator.comparingDouble(h -> GeoUtils.distanceKm(lat, lng, h.latitude(), h.longitude())))
                .orElse(FALLBACK_HOSPITALS.get(0));
    }

    private String formatMedicalNotes(MedicalRecordExternalDto record) {
        StringBuilder sb = new StringBuilder();
        if (record.groupeSanguin() != null && !record.groupeSanguin().isBlank()) {
            sb.append("Groupe: ").append(record.groupeSanguin());
        }
        if (record.allergies() != null && !record.allergies().isBlank()) {
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append("Allergies: ").append(record.allergies());
        }
        if (record.antecedents() != null && !record.antecedents().isBlank()) {
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append("Antécédents: ").append(record.antecedents());
        }
        if (record.traitements() != null && !record.traitements().isBlank()) {
            if (!sb.isEmpty()) sb.append(" | ");
            sb.append("Traitements: ").append(record.traitements());
        }
        return sb.isEmpty() ? "Aucune note médicale" : sb.toString();
    }
}
