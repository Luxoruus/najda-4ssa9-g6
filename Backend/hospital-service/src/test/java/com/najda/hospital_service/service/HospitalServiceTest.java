package com.najda.hospital_service.service;

import com.najda.hospital_service.dto.NearestHospitalResponse;
import com.najda.hospital_service.entity.Hospital;
import com.najda.hospital_service.exception.BadRequestException;
import com.najda.hospital_service.exception.ResourceNotFoundException;
import com.najda.hospital_service.repository.BedAvailabilityRepository;
import com.najda.hospital_service.repository.EmergencyArrivalRepository;
import com.najda.hospital_service.repository.EquipmentRepository;
import com.najda.hospital_service.repository.HospitalRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de HospitalService (suppression et recherche du plus proche) :
 * les repositories sont simulés avec Mockito
 * (aucune base de données, aucun contexte Spring).
 */
@ExtendWith(MockitoExtension.class)
class HospitalServiceTest {

    @Mock
    private HospitalRepository hospitalRepository;

    @Mock
    private BedAvailabilityRepository bedAvailabilityRepository;

    @Mock
    private EquipmentRepository equipmentRepository;

    @Mock
    private EmergencyArrivalRepository emergencyArrivalRepository;

    @InjectMocks
    private HospitalService hospitalService;

    @Test
    @DisplayName("delete supprime les lits, puis les équipements, puis les arrivées, puis l'hôpital")
    void delete_ordreDesSuppressions() {
        when(hospitalRepository.existsById(5L)).thenReturn(true);

        hospitalService.delete(5L);

        // Vérifie l'ordre exact des appels (sinon les clés étrangères bloqueraient la suppression)
        InOrder ordre = inOrder(bedAvailabilityRepository, equipmentRepository,
                emergencyArrivalRepository, hospitalRepository);
        ordre.verify(bedAvailabilityRepository).deleteByHospitalId(5L);
        ordre.verify(equipmentRepository).deleteByHospitalId(5L);
        ordre.verify(emergencyArrivalRepository).deleteByHospitalId(5L);
        ordre.verify(hospitalRepository).deleteById(5L);
    }

    @Test
    @DisplayName("delete renvoie 404 si l'hôpital n'existe pas, sans rien supprimer")
    void delete_hopitalInconnu_404() {
        when(hospitalRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> hospitalService.delete(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
        verify(bedAvailabilityRepository, never()).deleteByHospitalId(anyLong());
        verify(equipmentRepository, never()).deleteByHospitalId(anyLong());
        verify(emergencyArrivalRepository, never()).deleteByHospitalId(anyLong());
        verify(hospitalRepository, never()).deleteById(anyLong());
    }

    // ===================== Recherche de l'hôpital le plus proche =====================

    // Point de départ : Tunis centre
    private static final double LAT = 36.80;
    private static final double LNG = 10.18;

    // Hôpital proche de Tunis centre (~1,9 km) et hôpital plus lointain (La Marsa, ~13 km)
    private final Hospital proche =
            new Hospital(1L, "CHU Charles Nicolle", "Tunis", "000", 36.7986, 10.1583, true);
    private final Hospital lointain =
            new Hospital(3L, "CHU Mongi Slim", "La Marsa", "000", 36.8825, 10.3125, true);

    @Test
    @DisplayName("nearest sans spécialité : comportement inchangé, le plus proche des hôpitaux avec urgences")
    void nearest_sansSpecialite_comportementInchange() {
        when(hospitalRepository.findByEmergencyServiceTrue()).thenReturn(List.of(lointain, proche));

        NearestHospitalResponse response = hospitalService.findNearest(LAT, LNG, null);

        assertThat(response.id()).isEqualTo(1L);
        assertThat(response.distanceKm()).isBetween(1.8, 2.1);
        // Le filtre par lits n'est pas utilisé
        verify(hospitalRepository, never()).findEmergencyHospitalsWithFreeBeds(anyString());
    }

    @Test
    @DisplayName("nearest avec spécialité vide (espaces) : traité comme sans spécialité")
    void nearest_specialiteVide_commeSansSpecialite() {
        when(hospitalRepository.findByEmergencyServiceTrue()).thenReturn(List.of(proche));

        NearestHospitalResponse response = hospitalService.findNearest(LAT, LNG, "   ");

        assertThat(response.id()).isEqualTo(1L);
        verify(hospitalRepository, never()).findEmergencyHospitalsWithFreeBeds(anyString());
    }

    @Test
    @DisplayName("nearest avec spécialité : un hôpital plus proche sans lit libre est écarté au profit d'un plus lointain")
    void nearest_avecSpecialite_procheSansLitEcarte() {
        // L'hôpital proche n'a pas de lit TRAUMA libre : la requête filtrée ne renvoie que le lointain
        when(hospitalRepository.findEmergencyHospitalsWithFreeBeds("TRAUMA")).thenReturn(List.of(lointain));

        NearestHospitalResponse response = hospitalService.findNearest(LAT, LNG, "TRAUMA");

        assertThat(response.id()).isEqualTo(3L);
        assertThat(response.name()).isEqualTo("CHU Mongi Slim");
        assertThat(response.distanceKm()).isGreaterThan(10.0);
        // La liste de tous les hôpitaux avec urgences n'est pas utilisée
        verify(hospitalRepository, never()).findByEmergencyServiceTrue();
    }

    @Test
    @DisplayName("nearest avec spécialité : plusieurs candidats, le plus proche est choisi")
    void nearest_avecSpecialite_plusProcheParmiCandidats() {
        when(hospitalRepository.findEmergencyHospitalsWithFreeBeds("CARDIOLOGY"))
                .thenReturn(List.of(lointain, proche));

        NearestHospitalResponse response = hospitalService.findNearest(LAT, LNG, "CARDIOLOGY");

        assertThat(response.id()).isEqualTo(1L);
    }

    @Test
    @DisplayName("nearest : code de spécialité insensible à la casse et aux espaces")
    void nearest_specialiteMinuscules() {
        when(hospitalRepository.findEmergencyHospitalsWithFreeBeds("TRAUMA")).thenReturn(List.of(proche));

        NearestHospitalResponse response = hospitalService.findNearest(LAT, LNG, " trauma ");

        assertThat(response.id()).isEqualTo(1L);
        verify(hospitalRepository).findEmergencyHospitalsWithFreeBeds("TRAUMA");
    }

    @Test
    @DisplayName("nearest : aucun hôpital avec lits libres pour la spécialité -> 404")
    void nearest_aucunCandidat_404() {
        when(hospitalRepository.findEmergencyHospitalsWithFreeBeds("TRAUMA")).thenReturn(List.of());

        assertThatThrownBy(() -> hospitalService.findNearest(LAT, LNG, "trauma"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Aucun hôpital avec urgences et lits libres pour la spécialité TRAUMA");
    }

    @Test
    @DisplayName("nearest : code de spécialité inconnu -> 404")
    void nearest_specialiteInconnue_404() {
        // Aucune ligne de lits n'a ce code : la requête filtrée ne renvoie rien
        when(hospitalRepository.findEmergencyHospitalsWithFreeBeds("XYZ")).thenReturn(List.of());

        assertThatThrownBy(() -> hospitalService.findNearest(LAT, LNG, "XYZ"))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("XYZ");
    }

    @Test
    @DisplayName("nearest : latitude invalide -> 400, même avec une spécialité, sans accès aux données")
    void nearest_latitudeInvalide_400() {
        assertThatThrownBy(() -> hospitalService.findNearest(200.0, LNG, "TRAUMA"))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("latitude");
        verify(hospitalRepository, never()).findEmergencyHospitalsWithFreeBeds(anyString());
        verify(hospitalRepository, never()).findByEmergencyServiceTrue();
    }
}
