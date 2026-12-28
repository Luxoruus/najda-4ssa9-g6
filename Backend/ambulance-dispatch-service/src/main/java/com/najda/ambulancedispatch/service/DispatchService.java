package com.najda.ambulancedispatch.service;

import com.najda.ambulancedispatch.client.ExternalIntegrationService;
import com.najda.ambulancedispatch.client.ExternalIntegrationService.ResolvedHospital;
import com.najda.ambulancedispatch.client.ExternalIntegrationService.ResolvedPatient;
import com.najda.ambulancedispatch.config.RabbitConfig;
import com.najda.ambulancedispatch.dto.*;
import com.najda.ambulancedispatch.entity.*;
import com.najda.ambulancedispatch.event.EventPublisher;
import com.najda.ambulancedispatch.event.IncidentCreatedEvent;
import com.najda.ambulancedispatch.exception.BadRequestException;
import com.najda.ambulancedispatch.exception.ConflictException;
import com.najda.ambulancedispatch.exception.ResourceNotFoundException;
import com.najda.ambulancedispatch.mapper.DispatchMapper;
import com.najda.ambulancedispatch.repository.AmbulanceRepository;
import com.najda.ambulancedispatch.repository.CrewRepository;
import com.najda.ambulancedispatch.repository.DispatchRepository;
import com.najda.ambulancedispatch.repository.PendingIncidentRetryRepository;
import com.najda.ambulancedispatch.repository.RouteRepository;
import com.najda.ambulancedispatch.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
@Transactional
@RequiredArgsConstructor
public class DispatchService {

    /** Progressive PostGIS search radii in meters: 5 km, 10 km, 25 km, 50 km (Dossier 6.5). */
    private static final List<Double> SEARCH_RADII_METERS = List.of(5_000.0, 10_000.0, 25_000.0, 50_000.0);

    private static final Set<DispatchStatus> ACTIVE_STATUSES = Set.of(
            DispatchStatus.ASSIGNED,
            DispatchStatus.EN_ROUTE,
            DispatchStatus.ON_SITE,
            DispatchStatus.TRANSPORTING,
            DispatchStatus.AT_HOSPITAL
    );

    private final DispatchRepository dispatchRepository;
    private final AmbulanceRepository ambulanceRepository;
    private final CrewRepository crewRepository;
    private final RouteRepository routeRepository;
    private final PendingIncidentRetryRepository retryRepository;
    private final ExternalIntegrationService integrationService;
    private final EventPublisher eventPublisher;

    @Value("${najda.spatial.postgis-enabled:true}")
    private boolean postgisEnabled;

    /**
     * Automatic dispatch (PostGIS 5 -> 10 -> 25 -> 50 km + Hospital Feign + AmbulanceAssigned event).
     */
    @Transactional(noRollbackFor = ConflictException.class)
    public DispatchResponse autoDispatch(AutoDispatchRequest request) {
        return autoDispatchInternal(request, true);
    }

    /**
     * Retry invoked by PendingDispatchRetryScheduler (does not emit duplicate NoAmbulanceAvailable events).
     */
    @Transactional(noRollbackFor = ConflictException.class)
    public DispatchResponse tryAutoDispatchForRetry(PendingIncidentRetry item) {
        return autoDispatchInternal(new AutoDispatchRequest(
                item.getPatientId(),
                item.getIncidentId(),
                item.getPickupLat(),
                item.getPickupLng(),
                item.getPatientAddress(),
                item.getSeverity(),
                item.getRequiredType(),
                item.getRequiredSpecialty(),
                null
        ), false);
    }

    private DispatchResponse autoDispatchInternal(AutoDispatchRequest request, boolean publishNoAmbulanceEvent) {
        if (dispatchRepository.existsByPatientIdAndStatusIn(request.patientId(), ACTIVE_STATUSES)) {
            throw new ConflictException("Patient " + request.patientId() + " already has an active dispatch");
        }

        SeverityLevel severity = request.severity() != null ? request.severity() : SeverityLevel.HIGH;
        AmbulanceType requiredType = request.requiredType() != null
                ? request.requiredType()
                : (severity == SeverityLevel.CRITICAL ? AmbulanceType.MEDICALIZED : AmbulanceType.BASIC);
        String specialty = (request.requiredSpecialty() != null && !request.requiredSpecialty().isBlank())
                ? request.requiredSpecialty().trim()
                : "GENERAL_EMERGENCY";

        Ambulance selected = selectNearestAvailableAmbulance(request.pickupLat(), request.pickupLng(), requiredType);
        if (selected == null) {
            if (publishNoAmbulanceEvent) {
                eventPublisher.publishNoAmbulanceAvailable(
                        request.patientId(),
                        normalizeId(request.incidentId()),
                        "Aucune ambulance disponible dans un rayon de 50 km pour patientId=" + request.patientId()
                );
            }
            throw new ConflictException("No available ambulance with an active crew found within 50 km");
        }

        return createAndPersistDispatch(
                request.patientId(),
                request.incidentId(),
                selected,
                request.pickupLat(),
                request.pickupLng(),
                request.patientAddress(),
                severity,
                requiredType,
                specialty,
                request.hospitalId()
        );
    }

    /**
     * Triggered by IncidentCreated RabbitMQ event. If no ambulance is available,
     * queues a retry every 30s (up to 5 attempts) per Dossier 6.5.
     */
    @Transactional(noRollbackFor = ConflictException.class)
    public DispatchResponse autoDispatchFromEvent(IncidentCreatedEvent event) {
        if (event == null || event.patientId() == null || event.latitude() == null || event.longitude() == null) {
            throw new BadRequestException("IncidentCreatedEvent requires patientId, latitude and longitude");
        }
        Long normalizedIncidentId = normalizeId(event.incidentId());
        try {
            return autoDispatchInternal(new AutoDispatchRequest(
                    event.patientId(),
                    normalizedIncidentId,
                    event.latitude(),
                    event.longitude(),
                    event.address(),
                    event.severity(),
                    event.requiredType(),
                    event.requiredSpecialty(),
                    null
            ), true);
        } catch (ConflictException ex) {
            boolean alreadyActive = dispatchRepository.existsByPatientIdAndStatusIn(event.patientId(), ACTIVE_STATUSES);
            boolean retryAlreadyQueued = normalizedIncidentId != null
                    && retryRepository.existsByIncidentIdAndResolvedFalse(normalizedIncidentId);
            if (!alreadyActive && !retryAlreadyQueued) {
                PendingIncidentRetry retry = new PendingIncidentRetry();
                retry.setPatientId(event.patientId());
                retry.setIncidentId(normalizedIncidentId);
                retry.setPickupLat(event.latitude());
                retry.setPickupLng(event.longitude());
                retry.setPatientAddress(event.address());
                retry.setSeverity(event.severity() != null ? event.severity() : SeverityLevel.HIGH);
                retry.setRequiredType(event.requiredType());
                retry.setRequiredSpecialty(event.requiredSpecialty());
                retry.setAttempts(1);
                retry.setResolved(false);
                retry.setCreatedAt(Instant.now());
                retry.setNextRetryAt(Instant.now().plusSeconds(30));
                retryRepository.save(retry);
            }
            throw ex;
        }
    }

    /**
     * Operator manual dispatch (POST /api/v1/dispatches).
     */
    public DispatchResponse manualDispatch(ManualDispatchRequest request) {
        if (dispatchRepository.existsByPatientIdAndStatusIn(request.patientId(), ACTIVE_STATUSES)) {
            throw new ConflictException("Patient " + request.patientId() + " already has an active dispatch");
        }

        Ambulance ambulance = ambulanceRepository.findById(request.ambulanceId())
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance", request.ambulanceId()));

        if (ambulance.getStatus() != AmbulanceStatus.AVAILABLE) {
            throw new ConflictException("Ambulance " + ambulance.getId()
                    + " is not AVAILABLE (current status: " + ambulance.getStatus() + ")");
        }
        if (ambulance.getCrew() == null || !ambulance.getCrew().isActive()) {
            throw new ConflictException("Ambulance " + ambulance.getId() + " has no active crew assigned");
        }

        SeverityLevel severity = request.severity() != null ? request.severity() : SeverityLevel.HIGH;
        String specialty = (request.requiredSpecialty() != null && !request.requiredSpecialty().isBlank())
                ? request.requiredSpecialty().trim()
                : "GENERAL_EMERGENCY";

        return createAndPersistDispatch(
                request.patientId(),
                request.incidentId(),
                ambulance,
                request.pickupLat(),
                request.pickupLng(),
                request.patientAddress(),
                severity,
                ambulance.getType(),
                specialty,
                request.hospitalId()
        );
    }

    @Transactional(readOnly = true)
    public boolean hasActiveDispatch(Long patientId) {
        return patientId != null && dispatchRepository.existsByPatientIdAndStatusIn(patientId, ACTIVE_STATUSES);
    }

    @Transactional(readOnly = true)
    public List<DispatchResponse> search(DispatchStatus status, Long patientId, Long ambulanceId, Long hospitalId, Long incidentId) {
        return dispatchRepository.search(status, patientId, ambulanceId, hospitalId, incidentId).stream()
                .map(DispatchMapper::toDispatchResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DispatchResponse findById(Long id) {
        return DispatchMapper.toDispatchResponse(getDispatch(id));
    }

    @Transactional(readOnly = true)
    public List<DispatchResponse> findByPatientId(Long patientId) {
        return dispatchRepository.findByPatientIdOrderByAssignedAtDesc(patientId).stream()
                .map(DispatchMapper::toDispatchResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public DispatchResponse findActiveByPatientId(Long patientId) {
        Dispatch dispatch = dispatchRepository
                .findFirstByPatientIdAndStatusInOrderByAssignedAtDesc(patientId, ACTIVE_STATUSES)
                .orElseThrow(() -> new ResourceNotFoundException("No active dispatch found for patientId: " + patientId));
        return DispatchMapper.toDispatchResponse(dispatch);
    }

    @Transactional(readOnly = true)
    public DispatchResponse findCurrentForParamedic(Long ambulanceId, String paramedicUserId) {
        Long targetAmbId = ambulanceId;
        if (targetAmbId == null && paramedicUserId != null && !paramedicUserId.isBlank()) {
            Crew crew = crewRepository.findActiveByMemberKeycloakUserId(paramedicUserId.trim())
                    .orElseThrow(() -> new ResourceNotFoundException(
                            "No active crew found for paramedicUserId: " + paramedicUserId));
            if (crew.getAmbulance() == null) {
                throw new ResourceNotFoundException("Crew for paramedic " + paramedicUserId + " has no ambulance");
            }
            targetAmbId = crew.getAmbulance().getId();
        }
        if (targetAmbId == null) {
            throw new BadRequestException("Provide either ambulanceId or paramedicUserId");
        }
        final Long resolvedAmbId = targetAmbId;
        Dispatch dispatch = dispatchRepository
                .findFirstByAmbulanceIdAndStatusInOrderByAssignedAtDesc(resolvedAmbId, ACTIVE_STATUSES)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "No active dispatch found for ambulanceId: " + resolvedAmbId));
        return DispatchMapper.toDispatchResponse(dispatch);
    }

    @Transactional(readOnly = true)
    public List<RouteResponse> getRoutes(Long dispatchId) {
        getDispatch(dispatchId);
        return routeRepository.findByDispatchIdOrderByIdAsc(dispatchId).stream()
                .map(DispatchMapper::toRouteResponse)
                .toList();
    }

    public DispatchResponse updateStatus(Long id, DispatchStatus targetStatus) {
        Dispatch dispatch = getDispatch(id);
        if (targetStatus == DispatchStatus.CANCELLED) {
            return cancel(id, "Annulation via mise à jour de statut");
        }
        if (!dispatch.getStatus().canTransitionTo(targetStatus)) {
            throw new ConflictException("Invalid dispatch status transition from "
                    + dispatch.getStatus() + " to " + targetStatus);
        }

        Instant now = Instant.now();
        Ambulance ambulance = dispatch.getAmbulance();
        dispatch.setStatus(targetStatus);

        switch (targetStatus) {
            case EN_ROUTE -> {
                dispatch.setEnRouteAt(now);
                eventPublisher.publishDispatchEvent(
                        "AmbulanceEnRoute", RabbitConfig.RK_AMBULANCE_ENROUTE, dispatch,
                        "Ambulance " + ambulance.getPlateNumber() + " en route vers le patient #" + dispatch.getPatientId());
            }
            case ON_SITE -> {
                dispatch.setOnSiteAt(now);
                ambulance.setLocation(GeoUtils.toPoint(dispatch.getPickupLat(), dispatch.getPickupLng()));
                ambulance.setLastPositionAt(now);
                ambulanceRepository.save(ambulance);
                eventPublisher.publishDispatchEvent(
                        "AmbulanceOnSite", RabbitConfig.RK_AMBULANCE_ONSITE, dispatch,
                        "Ambulance " + ambulance.getPlateNumber() + " sur place (patientId=" + dispatch.getPatientId() + ")");
            }
            case TRANSPORTING -> {
                dispatch.setTransportingAt(now);
                switchActiveLeg(dispatch, RouteLeg.TO_HOSPITAL);
                eventPublisher.publishDispatchEvent(
                        "PatientTransportStarted", RabbitConfig.RK_TRANSPORT_STARTED, dispatch,
                        "Transport du patient #" + dispatch.getPatientId() + " vers " + dispatch.getHospitalName());
            }
            case AT_HOSPITAL -> {
                dispatch.setAtHospitalAt(now);
                if (dispatch.getHospitalLat() != null && dispatch.getHospitalLng() != null) {
                    ambulance.setLocation(GeoUtils.toPoint(dispatch.getHospitalLat(), dispatch.getHospitalLng()));
                    ambulance.setLastPositionAt(now);
                    ambulanceRepository.save(ambulance);
                }
                eventPublisher.publishDispatchEvent(
                        "PatientDelivered", RabbitConfig.RK_PATIENT_DELIVERED, dispatch,
                        "Patient #" + dispatch.getPatientId() + " déposé à " + dispatch.getHospitalName());
            }
            case COMPLETED -> {
                dispatch.setCompletedAt(now);
                dispatch.getRoutes().forEach(r -> r.setCurrentLeg(false));
                ambulance.setStatus(AmbulanceStatus.AVAILABLE);
                ambulanceRepository.save(ambulance);
                eventPublisher.publishDispatchEvent(
                        "DispatchCompleted", RabbitConfig.RK_DISPATCH_COMPLETED, dispatch,
                        "Mission #" + dispatch.getId() + " clôturée; ambulance " + ambulance.getPlateNumber() + " libérée");
            }
            default -> {
            }
        }

        return DispatchMapper.toDispatchResponse(dispatchRepository.save(dispatch));
    }

    public DispatchResponse reassignAmbulance(Long dispatchId, Long newAmbulanceId) {
        Dispatch dispatch = getDispatch(dispatchId);
        if (dispatch.getStatus() != DispatchStatus.ASSIGNED && dispatch.getStatus() != DispatchStatus.EN_ROUTE) {
            throw new ConflictException("Reassignment only allowed when ASSIGNED or EN_ROUTE (current: "
                    + dispatch.getStatus() + ")");
        }

        Ambulance oldAmbulance = dispatch.getAmbulance();
        if (oldAmbulance.getId().equals(newAmbulanceId)) {
            throw new ConflictException("Dispatch " + dispatchId + " is already assigned to ambulance " + newAmbulanceId);
        }

        Ambulance newAmbulance = ambulanceRepository.findById(newAmbulanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance", newAmbulanceId));

        if (newAmbulance.getStatus() != AmbulanceStatus.AVAILABLE) {
            throw new ConflictException("Target ambulance " + newAmbulanceId + " is not AVAILABLE");
        }
        if (newAmbulance.getCrew() == null || !newAmbulance.getCrew().isActive()) {
            throw new ConflictException("Target ambulance " + newAmbulanceId + " has no active crew");
        }

        oldAmbulance.setStatus(AmbulanceStatus.AVAILABLE);
        ambulanceRepository.save(oldAmbulance);

        newAmbulance.setStatus(AmbulanceStatus.BUSY);
        ambulanceRepository.save(newAmbulance);

        double ambLat = GeoUtils.getLatitude(newAmbulance.getLocation());
        double ambLng = GeoUtils.getLongitude(newAmbulance.getLocation());
        double distToPatient = GeoUtils.distanceKm(ambLat, ambLng, dispatch.getPickupLat(), dispatch.getPickupLng());
        int etaToPatient = GeoUtils.estimateEtaMinutes(distToPatient);

        dispatch.setAmbulance(newAmbulance);
        dispatch.setStatus(DispatchStatus.ASSIGNED);
        dispatch.setAssignedAt(Instant.now());
        dispatch.setEnRouteAt(null);
        dispatch.setDistanceToPatientKm(distToPatient);
        dispatch.setEtaToPatientMinutes(etaToPatient);

        dispatch.getRoutes().stream()
                .filter(r -> r.getLeg() == RouteLeg.TO_PATIENT)
                .findFirst()
                .ifPresent(route -> {
                    route.setOriginLat(ambLat);
                    route.setOriginLng(ambLng);
                    route.setDistanceKm(distToPatient);
                    route.setDurationMinutes(etaToPatient);
                    route.setCurrentLeg(true);
                });

        Dispatch saved = dispatchRepository.save(dispatch);
        eventPublisher.publishDispatchEvent(
                "AmbulanceAssigned", RabbitConfig.RK_AMBULANCE_ASSIGNED, saved,
                "Réaffectation : ambulance " + newAmbulance.getPlateNumber() + " envoyée au patient #" + saved.getPatientId());
        return DispatchMapper.toDispatchResponse(saved);
    }

    public DispatchResponse cancel(Long id, String reason) {
        Dispatch dispatch = getDispatch(id);
        if (!dispatch.getStatus().isActive()) {
            throw new ConflictException("Dispatch " + id + " is already in terminal status " + dispatch.getStatus());
        }

        dispatch.setStatus(DispatchStatus.CANCELLED);
        dispatch.setCancelledAt(Instant.now());
        dispatch.setCancelReason(reason);
        dispatch.getRoutes().forEach(r -> r.setCurrentLeg(false));

        Ambulance ambulance = dispatch.getAmbulance();
        ambulance.setStatus(AmbulanceStatus.AVAILABLE);
        ambulanceRepository.save(ambulance);

        Dispatch saved = dispatchRepository.save(dispatch);
        eventPublisher.publishDispatchEvent(
                "DispatchCancelled", RabbitConfig.RK_DISPATCH_CANCELLED, saved,
                "Mission annulée (" + reason + "); ambulance " + ambulance.getPlateNumber() + " libérée");
        return DispatchMapper.toDispatchResponse(saved);
    }

    public void cancelByIncidentId(Long incidentId, String reason) {
        resolvePendingRetries(incidentId, null);
        dispatchRepository.findFirstByIncidentIdOrderByAssignedAtDesc(incidentId)
                .filter(d -> d.getStatus().isActive())
                .ifPresent(d -> cancel(d.getId(), reason != null ? reason : "Incident annulé"));
    }

    public void completeByIncidentId(Long incidentId) {
        resolvePendingRetries(incidentId, null);
        dispatchRepository.findFirstByIncidentIdOrderByAssignedAtDesc(incidentId)
                .filter(d -> d.getStatus().isActive())
                .ifPresent(d -> {
                    d.setStatus(DispatchStatus.COMPLETED);
                    d.setCompletedAt(Instant.now());
                    d.getRoutes().forEach(r -> r.setCurrentLeg(false));
                    Ambulance amb = d.getAmbulance();
                    amb.setStatus(AmbulanceStatus.AVAILABLE);
                    ambulanceRepository.save(amb);
                    Dispatch saved = dispatchRepository.save(d);
                    eventPublisher.publishDispatchEvent(
                            "DispatchCompleted", RabbitConfig.RK_DISPATCH_COMPLETED, saved,
                            "Clôture suite à IncidentClosed; ambulance " + amb.getPlateNumber() + " libérée");
                });
    }

    public void updateAmbulancePosition(Long ambulanceId, double latitude, double longitude) {
        Instant now = Instant.now();
        ambulanceRepository.findById(ambulanceId).ifPresent(amb -> {
            amb.setLocation(GeoUtils.toPoint(latitude, longitude));
            amb.setLastPositionAt(now);
            ambulanceRepository.save(amb);
        });
        dispatchRepository.findFirstByAmbulanceIdAndStatusInOrderByAssignedAtDesc(ambulanceId, ACTIVE_STATUSES)
                .ifPresent(d -> {
                    if (d.getStatus() == DispatchStatus.ASSIGNED || d.getStatus() == DispatchStatus.EN_ROUTE) {
                        double dist = GeoUtils.distanceKm(latitude, longitude, d.getPickupLat(), d.getPickupLng());
                        d.setDistanceToPatientKm(dist);
                        d.setEtaToPatientMinutes(GeoUtils.estimateEtaMinutes(dist));
                        dispatchRepository.save(d);
                    } else if (d.getStatus() == DispatchStatus.TRANSPORTING
                            && d.getHospitalLat() != null && d.getHospitalLng() != null) {
                        double dist = GeoUtils.distanceKm(latitude, longitude, d.getHospitalLat(), d.getHospitalLng());
                        d.setDistanceToHospitalKm(dist);
                        d.setEtaToHospitalMinutes(GeoUtils.estimateEtaMinutes(dist));
                        dispatchRepository.save(d);
                    }
                });
    }

    public void handleAmbulanceArrived(Long ambulanceId, Long dispatchId, String targetType) {
        handleAmbulanceArrived(ambulanceId, dispatchId, null, targetType, null);
    }

    public void handleAmbulanceArrived(Long ambulanceId, Long dispatchId, Long incidentId,
                                       String targetType, String destinationId) {
        Dispatch target = null;
        if (dispatchId != null) {
            target = dispatchRepository.findById(dispatchId).orElse(null);
        }
        if (target == null && incidentId != null) {
            target = dispatchRepository.findFirstByIncidentIdOrderByAssignedAtDesc(incidentId)
                    .filter(d -> d.getStatus().isActive())
                    .orElse(null);
        }
        if (target == null && ambulanceId != null) {
            target = dispatchRepository
                    .findFirstByAmbulanceIdAndStatusInOrderByAssignedAtDesc(ambulanceId, ACTIVE_STATUSES)
                    .orElse(null);
        }
        if (target == null || !target.getStatus().isActive()) {
            return;
        }

        if ("HOSPITAL".equalsIgnoreCase(targetType)) {
            if (target.getStatus().canTransitionTo(DispatchStatus.AT_HOSPITAL)) {
                updateStatus(target.getId(), DispatchStatus.AT_HOSPITAL);
            }
        } else if ("PATIENT".equalsIgnoreCase(targetType) || "SCENE".equalsIgnoreCase(targetType)) {
            if (target.getStatus().canTransitionTo(DispatchStatus.ON_SITE)) {
                updateStatus(target.getId(), DispatchStatus.ON_SITE);
            }
        } else {
            if (target.getStatus() == DispatchStatus.TRANSPORTING) {
                updateStatus(target.getId(), DispatchStatus.AT_HOSPITAL);
            } else if (target.getStatus() == DispatchStatus.ASSIGNED || target.getStatus() == DispatchStatus.EN_ROUTE) {
                updateStatus(target.getId(), DispatchStatus.ON_SITE);
            }
        }
    }

    @Transactional(readOnly = true)
    public DispatchStatsResponse getStats() {
        long available = ambulanceRepository.countByStatus(AmbulanceStatus.AVAILABLE);
        long busy = ambulanceRepository.countByStatus(AmbulanceStatus.BUSY);
        long offline = ambulanceRepository.countByStatus(AmbulanceStatus.OFFLINE);

        List<Dispatch> allDispatches = dispatchRepository.findAll();
        long active = allDispatches.stream().filter(d -> d.getStatus().isActive()).count();
        long completed = allDispatches.stream().filter(d -> d.getStatus() == DispatchStatus.COMPLETED).count();
        long cancelled = allDispatches.stream().filter(d -> d.getStatus() == DispatchStatus.CANCELLED).count();

        double avgEta = allDispatches.stream()
                .map(Dispatch::getEtaToPatientMinutes)
                .filter(Objects::nonNull)
                .mapToInt(Integer::intValue)
                .average()
                .orElse(0.0);

        double avgDuration = allDispatches.stream()
                .filter(d -> d.getCompletedAt() != null && d.getAssignedAt() != null)
                .mapToDouble(d -> Duration.between(d.getAssignedAt(), d.getCompletedAt()).toSeconds() / 60.0)
                .average()
                .orElse(0.0);

        Map<DispatchStatus, Long> byStatus = new EnumMap<>(DispatchStatus.class);
        for (DispatchStatus s : DispatchStatus.values()) {
            byStatus.put(s, dispatchRepository.countByStatus(s));
        }

        return new DispatchStatsResponse(
                available + busy + offline,
                available,
                busy,
                offline,
                allDispatches.size(),
                active,
                completed,
                cancelled,
                Math.round(avgEta * 100.0) / 100.0,
                Math.round(avgDuration * 100.0) / 100.0,
                byStatus
        );
    }

    private DispatchResponse createAndPersistDispatch(Long patientId, Long incidentId, Ambulance ambulance,
                                                      double pickupLat, double pickupLng, String patientAddress,
                                                      SeverityLevel severity, AmbulanceType requiredType,
                                                      String specialty, Long preferredHospitalId) {
        Long normalizedIncidentId = normalizeId(incidentId);
        Long normalizedHospitalId = normalizeId(preferredHospitalId);

        ResolvedPatient patient = integrationService.resolvePatient(patientId);
        ResolvedHospital hospital = integrationService.resolveHospital(normalizedHospitalId, pickupLat, pickupLng, specialty);

        ambulance.setStatus(AmbulanceStatus.BUSY);
        ambulanceRepository.save(ambulance);

        double ambLat = GeoUtils.getLatitude(ambulance.getLocation());
        double ambLng = GeoUtils.getLongitude(ambulance.getLocation());

        double distToPatient = GeoUtils.distanceKm(ambLat, ambLng, pickupLat, pickupLng);
        int etaToPatient = GeoUtils.estimateEtaMinutes(distToPatient);

        double distToHospital = GeoUtils.distanceKm(pickupLat, pickupLng, hospital.latitude(), hospital.longitude());
        int etaToHospital = GeoUtils.estimateEtaMinutes(distToHospital);

        Dispatch dispatch = new Dispatch();
        dispatch.setPatientId(patientId);
        dispatch.setIncidentId(normalizedIncidentId);
        dispatch.setAmbulance(ambulance);
        dispatch.setHospitalId(hospital.hospitalId());
        dispatch.setHospitalName(hospital.hospitalName());
        dispatch.setHospitalLat(hospital.latitude());
        dispatch.setHospitalLng(hospital.longitude());
        dispatch.setPickupLat(pickupLat);
        dispatch.setPickupLng(pickupLng);
        dispatch.setPatientAddress(patientAddress != null && !patientAddress.isBlank()
                ? patientAddress.trim()
                : "Coordonnées GPS (" + pickupLat + ", " + pickupLng + ")");
        dispatch.setSeverity(severity);
        dispatch.setRequiredType(requiredType);
        dispatch.setRequiredSpecialty(specialty);
        dispatch.setPatientFullName(patient.fullName());
        dispatch.setPatientPhone(patient.phone());
        dispatch.setPatientMedicalNotes(patient.medicalNotes());
        dispatch.setStatus(DispatchStatus.ASSIGNED);
        dispatch.setDistanceToPatientKm(distToPatient);
        dispatch.setEtaToPatientMinutes(etaToPatient);
        dispatch.setDistanceToHospitalKm(distToHospital);
        dispatch.setEtaToHospitalMinutes(etaToHospital);
        dispatch.setAssignedAt(Instant.now());

        dispatch.addRoute(new Route(RouteLeg.TO_PATIENT, ambLat, ambLng, pickupLat, pickupLng,
                distToPatient, etaToPatient, true));
        dispatch.addRoute(new Route(RouteLeg.TO_HOSPITAL, pickupLat, pickupLng, hospital.latitude(), hospital.longitude(),
                distToHospital, etaToHospital, false));

        Dispatch saved = dispatchRepository.save(dispatch);
        resolvePendingRetries(normalizedIncidentId, patientId);
        eventPublisher.publishDispatchEvent(
                "AmbulanceAssigned", RabbitConfig.RK_AMBULANCE_ASSIGNED, saved,
                "Ambulance " + ambulance.getPlateNumber() + " affectée au patient #" + patientId
                        + " (ETA: " + etaToPatient + " min) -> " + hospital.hospitalName());
        return DispatchMapper.toDispatchResponse(saved);
    }

    private Ambulance selectNearestAvailableAmbulance(double pickupLat, double pickupLng, AmbulanceType preferredType) {
        if (postgisEnabled) {
            String prefTypeName = preferredType != null ? preferredType.name() : AmbulanceType.BASIC.name();
            for (double radiusMeters : SEARCH_RADII_METERS) {
                Optional<Ambulance> match = ambulanceRepository.findNearestAvailablePostGis(
                        pickupLat, pickupLng, radiusMeters, prefTypeName);
                if (match.isPresent()) {
                    return match.get();
                }
            }
            // Fallback for parked idle ambulances whose GPS position has not updated in the last 5 minutes
            for (double radiusMeters : SEARCH_RADII_METERS) {
                Optional<Ambulance> match = ambulanceRepository.findNearestAvailablePostGisAnyFreshness(
                        pickupLat, pickupLng, radiusMeters, prefTypeName);
                if (match.isPresent()) {
                    return match.get();
                }
            }
            return null;
        }

        // Fallback for H2 dev/test mode: enforces exact same rules (AVAILABLE, active crew, pos < 5 min, 5/10/25/50 km)
        Instant fiveMinutesAgo = Instant.now().minus(5, ChronoUnit.MINUTES);
        List<Ambulance> allEligible = ambulanceRepository.findByStatus(AmbulanceStatus.AVAILABLE).stream()
                .filter(a -> a.getCrew() != null && a.getCrew().isActive())
                .filter(a -> a.getLocation() != null)
                .toList();

        List<Ambulance> freshEligible = allEligible.stream()
                .filter(a -> a.getLastPositionAt() != null && !a.getLastPositionAt().isBefore(fiveMinutesAgo))
                .toList();

        Ambulance match = findClosestInRadii(freshEligible, pickupLat, pickupLng, preferredType);
        if (match != null) {
            return match;
        }
        return findClosestInRadii(allEligible, pickupLat, pickupLng, preferredType);
    }

    private Ambulance findClosestInRadii(List<Ambulance> candidates, double pickupLat, double pickupLng,
                                         AmbulanceType preferredType) {
        for (double radiusMeters : SEARCH_RADII_METERS) {
            double radiusKm = radiusMeters / 1000.0;
            Optional<Ambulance> preferredMatch = candidates.stream()
                    .filter(a -> a.getType() == preferredType)
                    .filter(a -> GeoUtils.distanceKm(pickupLat, pickupLng,
                            GeoUtils.getLatitude(a.getLocation()), GeoUtils.getLongitude(a.getLocation())) <= radiusKm)
                    .min(Comparator.comparingDouble(a -> GeoUtils.distanceKm(pickupLat, pickupLng,
                            GeoUtils.getLatitude(a.getLocation()), GeoUtils.getLongitude(a.getLocation()))));
            if (preferredMatch.isPresent()) {
                return preferredMatch.get();
            }

            Optional<Ambulance> anyMatch = candidates.stream()
                    .filter(a -> GeoUtils.distanceKm(pickupLat, pickupLng,
                            GeoUtils.getLatitude(a.getLocation()), GeoUtils.getLongitude(a.getLocation())) <= radiusKm)
                    .min(Comparator.comparingDouble(a -> GeoUtils.distanceKm(pickupLat, pickupLng,
                            GeoUtils.getLatitude(a.getLocation()), GeoUtils.getLongitude(a.getLocation()))));
            if (anyMatch.isPresent()) {
                return anyMatch.get();
            }
        }
        return null;
    }

    private void resolvePendingRetries(Long incidentId, Long patientId) {
        if (incidentId != null) {
            List<PendingIncidentRetry> byIncident = retryRepository.findByIncidentIdAndResolvedFalse(incidentId);
            if (!byIncident.isEmpty()) {
                byIncident.forEach(r -> r.setResolved(true));
                retryRepository.saveAll(byIncident);
            }
        }
        if (patientId != null) {
            List<PendingIncidentRetry> byPatient = retryRepository.findByPatientIdAndResolvedFalse(patientId);
            if (!byPatient.isEmpty()) {
                byPatient.forEach(r -> r.setResolved(true));
                retryRepository.saveAll(byPatient);
            }
        }
    }

    private Long normalizeId(Long id) {
        return (id != null && id > 0) ? id : null;
    }

    private void switchActiveLeg(Dispatch dispatch, RouteLeg activeLeg) {
        for (Route route : dispatch.getRoutes()) {
            route.setCurrentLeg(route.getLeg() == activeLeg);
        }
    }

    private Dispatch getDispatch(Long id) {
        return dispatchRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Dispatch", id));
    }
}
