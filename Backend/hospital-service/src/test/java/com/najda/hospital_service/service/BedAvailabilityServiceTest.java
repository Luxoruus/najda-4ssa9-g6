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
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests unitaires de BedAvailabilityService : les repositories sont simulés avec Mockito
 * (aucune base de données, aucun contexte Spring).
 */
@ExtendWith(MockitoExtension.class)
class BedAvailabilityServiceTest {

    @Mock
    private BedAvailabilityRepository bedAvailabilityRepository;

    @Mock
    private HospitalRepository hospitalRepository;

    @Mock
    private SpecialtyRepository specialtyRepository;

    @Mock
    private OutboxService outboxService;

    @InjectMocks
    private BedAvailabilityService bedAvailabilityService;

    // Validateur Bean Validation autonome, pour tester les annotations du DTO sans Spring
    private static ValidatorFactory validatorFactory;
    private static Validator validator;

    private final Hospital hospital =
            new Hospital(1L, "CHU Charles Nicolle", "Tunis", "000", 36.7986, 10.1583, true);
    private final Specialty trauma = new Specialty(10L, "TRAUMA", "Traumatologie");

    @BeforeAll
    static void creerValidateur() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        validator = validatorFactory.getValidator();
    }

    @AfterAll
    static void fermerValidateur() {
        validatorFactory.close();
    }

    @Test
    @DisplayName("GET : 404 si l'hôpital n'existe pas")
    void findByHospital_hopitalInconnu_404() {
        when(hospitalRepository.existsById(99L)).thenReturn(false);

        assertThatThrownBy(() -> bedAvailabilityService.findByHospital(99L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    @DisplayName("PATCH : 404 si l'hôpital n'existe pas")
    void updateBeds_hopitalInconnu_404() {
        when(hospitalRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bedAvailabilityService.updateBeds(99L, new BedUpdateRequest("TRAUMA", 5, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Hôpital");
        verify(bedAvailabilityRepository, never()).save(any());
    }

    @Test
    @DisplayName("PATCH : 404 si la spécialité n'existe pas")
    void updateBeds_specialiteInconnue_404() {
        when(hospitalRepository.findById(1L)).thenReturn(Optional.of(hospital));
        when(specialtyRepository.findByCode("XYZ")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bedAvailabilityService.updateBeds(1L, new BedUpdateRequest("XYZ", 5, null)))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("XYZ");
        verify(bedAvailabilityRepository, never()).save(any());
    }

    @Test
    @DisplayName("PATCH : 400 si les nombres de lits sont négatifs (validation du DTO)")
    void validation_litsNegatifs_400() {
        // Le refus des valeurs négatives est porté par les annotations @Min du DTO :
        // dans l'application, il produit un 400 avant même d'appeler le service.
        Set<ConstraintViolation<BedUpdateRequest>> violations =
                validator.validate(new BedUpdateRequest("TRAUMA", -1, -5));

        assertThat(violations)
                .extracting(v -> v.getPropertyPath().toString())
                .containsExactlyInAnyOrder("availableBeds", "totalBeds");
    }

    @Test
    @DisplayName("PATCH : 400 si totalBeds manque alors que la ligne doit être créée")
    void updateBeds_creationSansTotal_400() {
        when(hospitalRepository.findById(1L)).thenReturn(Optional.of(hospital));
        when(specialtyRepository.findByCode("TRAUMA")).thenReturn(Optional.of(trauma));
        when(bedAvailabilityRepository.findByHospitalIdAndSpecialtyId(1L, 10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> bedAvailabilityService.updateBeds(1L, new BedUpdateRequest("TRAUMA", 3, null)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("total");
        verify(bedAvailabilityRepository, never()).save(any());
        verifyNoInteractions(outboxService);
    }

    @Test
    @DisplayName("PATCH : 409 si les lits disponibles dépassent le total")
    void updateBeds_disponiblesSuperieursAuTotal_409() {
        BedAvailability existante = new BedAvailability(1L, hospital, trauma, 20, 8, LocalDateTime.now());
        when(hospitalRepository.findById(1L)).thenReturn(Optional.of(hospital));
        when(specialtyRepository.findByCode("TRAUMA")).thenReturn(Optional.of(trauma));
        when(bedAvailabilityRepository.findByHospitalIdAndSpecialtyId(1L, 10L)).thenReturn(Optional.of(existante));

        assertThatThrownBy(() -> bedAvailabilityService.updateBeds(1L, new BedUpdateRequest("TRAUMA", 25, null)))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("25")
                .hasMessageContaining("20");
        verify(bedAvailabilityRepository, never()).save(any());
        // La ligne n'a pas été modifiée et aucun événement n'est écrit
        assertThat(existante.getAvailableBeds()).isEqualTo(8);
        verifyNoInteractions(outboxService);
    }

    @Test
    @DisplayName("PATCH : mise à jour d'une ligne existante (code en minuscules accepté)")
    void updateBeds_miseAJour_ok() {
        LocalDateTime ancienneDate = LocalDateTime.now().minusDays(1);
        BedAvailability existante = new BedAvailability(1L, hospital, trauma, 20, 8, ancienneDate);
        when(hospitalRepository.findById(1L)).thenReturn(Optional.of(hospital));
        when(specialtyRepository.findByCode("TRAUMA")).thenReturn(Optional.of(trauma));
        when(bedAvailabilityRepository.findByHospitalIdAndSpecialtyId(1L, 10L)).thenReturn(Optional.of(existante));
        when(bedAvailabilityRepository.save(any(BedAvailability.class))).thenAnswer(inv -> inv.getArgument(0));

        BedAvailabilityResponse response =
                bedAvailabilityService.updateBeds(1L, new BedUpdateRequest(" trauma ", 5, null));

        assertThat(response.specialtyCode()).isEqualTo("TRAUMA");
        assertThat(response.totalBeds()).isEqualTo(20);       // total conservé
        assertThat(response.availableBeds()).isEqualTo(5);
        assertThat(response.updatedAt()).isAfter(ancienneDate);
        verify(bedAvailabilityRepository).save(existante);

        // Une ligne outbox hospital.capacity.updated avec les bons champs
        ArgumentCaptor<String> eventId = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueue(eq("hospital.capacity.updated"), eventId.capture(), payload.capture());
        CapacityUpdatedEvent event = (CapacityUpdatedEvent) payload.getValue();
        assertThat(event.eventId()).isEqualTo(eventId.getValue()).isNotBlank();
        assertThat(event.eventType()).isEqualTo("CapacityUpdated");
        assertThat(event.occurredAt()).isNotNull();
        assertThat(event.hospitalId()).isEqualTo(1L);
        assertThat(event.hospitalName()).isEqualTo("CHU Charles Nicolle");
        assertThat(event.specialtyCode()).isEqualTo("TRAUMA");
        assertThat(event.totalBeds()).isEqualTo(20);
        assertThat(event.availableBeds()).isEqualTo(5);
    }

    @Test
    @DisplayName("PATCH : création d'une nouvelle ligne quand totalBeds est fourni")
    void updateBeds_creation_ok() {
        when(hospitalRepository.findById(1L)).thenReturn(Optional.of(hospital));
        when(specialtyRepository.findByCode("TRAUMA")).thenReturn(Optional.of(trauma));
        when(bedAvailabilityRepository.findByHospitalIdAndSpecialtyId(1L, 10L)).thenReturn(Optional.empty());
        when(bedAvailabilityRepository.save(any(BedAvailability.class))).thenAnswer(inv -> inv.getArgument(0));

        BedAvailabilityResponse response =
                bedAvailabilityService.updateBeds(1L, new BedUpdateRequest("TRAUMA", 3, 10));

        assertThat(response.hospitalId()).isEqualTo(1L);
        assertThat(response.totalBeds()).isEqualTo(10);
        assertThat(response.availableBeds()).isEqualTo(3);
        assertThat(response.updatedAt()).isNotNull();

        // La création d'une ligne publie aussi CapacityUpdated
        ArgumentCaptor<Object> payload = ArgumentCaptor.forClass(Object.class);
        verify(outboxService).enqueue(eq("hospital.capacity.updated"), anyString(), payload.capture());
        CapacityUpdatedEvent event = (CapacityUpdatedEvent) payload.getValue();
        assertThat(event.totalBeds()).isEqualTo(10);
        assertThat(event.availableBeds()).isEqualTo(3);
    }
}
