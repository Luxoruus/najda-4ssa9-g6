package com.najda.ambulancedispatch.service;

import com.najda.ambulancedispatch.dto.AmbulanceRequest;
import com.najda.ambulancedispatch.dto.AmbulanceResponse;
import com.najda.ambulancedispatch.dto.LocationUpdateRequest;
import com.najda.ambulancedispatch.dto.NearestAmbulanceResponse;
import com.najda.ambulancedispatch.entity.Ambulance;
import com.najda.ambulancedispatch.entity.AmbulanceStatus;
import com.najda.ambulancedispatch.entity.AmbulanceType;
import com.najda.ambulancedispatch.entity.Crew;
import com.najda.ambulancedispatch.entity.Dispatch;
import com.najda.ambulancedispatch.entity.DispatchStatus;
import com.najda.ambulancedispatch.exception.ConflictException;
import com.najda.ambulancedispatch.exception.ResourceNotFoundException;
import com.najda.ambulancedispatch.mapper.DispatchMapper;
import com.najda.ambulancedispatch.repository.AmbulanceRepository;
import com.najda.ambulancedispatch.repository.CrewRepository;
import com.najda.ambulancedispatch.repository.DispatchRepository;
import com.najda.ambulancedispatch.util.GeoUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Service
@Transactional
@RequiredArgsConstructor
public class AmbulanceService {

    private static final Set<DispatchStatus> ACTIVE_DISPATCH_STATUSES = Set.of(
            DispatchStatus.ASSIGNED,
            DispatchStatus.EN_ROUTE,
            DispatchStatus.ON_SITE,
            DispatchStatus.TRANSPORTING,
            DispatchStatus.AT_HOSPITAL
    );

    private final AmbulanceRepository ambulanceRepository;
    private final CrewRepository crewRepository;
    private final DispatchRepository dispatchRepository;

    @Transactional(readOnly = true)
    public List<AmbulanceResponse> search(AmbulanceStatus status, AmbulanceType type) {
        return ambulanceRepository.search(status, type).stream()
                .map(DispatchMapper::toAmbulanceResponse)
                .toList();
    }

    @Transactional(readOnly = true)
    public AmbulanceResponse findById(Long id) {
        return DispatchMapper.toAmbulanceResponse(getAmbulance(id));
    }

    @Transactional(readOnly = true)
    public List<NearestAmbulanceResponse> findNearest(double lat, double lng,
                                                      double radiusKm, AmbulanceType type,
                                                      boolean onlyWithActiveCrew) {
        return ambulanceRepository.findByStatus(AmbulanceStatus.AVAILABLE).stream()
                .filter(amb -> type == null || amb.getType() == type)
                .filter(amb -> !onlyWithActiveCrew || (amb.getCrew() != null && amb.getCrew().isActive()))
                .filter(amb -> amb.getLocation() != null)
                .map(amb -> {
                    double ambLat = GeoUtils.getLatitude(amb.getLocation());
                    double ambLng = GeoUtils.getLongitude(amb.getLocation());
                    double dist = GeoUtils.distanceKm(lat, lng, ambLat, ambLng);
                    boolean hasActiveCrew = amb.getCrew() != null && amb.getCrew().isActive();
                    return new NearestAmbulanceResponse(
                            amb.getId(),
                            amb.getPlateNumber(),
                            amb.getType(),
                            amb.getStatus(),
                            amb.getBaseName(),
                            ambLat,
                            ambLng,
                            hasActiveCrew,
                            dist,
                            GeoUtils.estimateEtaMinutes(dist)
                    );
                })
                .filter(c -> c.distanceKm() <= radiusKm)
                .sorted(Comparator.comparingDouble(NearestAmbulanceResponse::distanceKm))
                .toList();
    }

    public AmbulanceResponse create(AmbulanceRequest request) {
        String plate = request.plateNumber().trim().toUpperCase();
        if (ambulanceRepository.existsByPlateNumberIgnoreCase(plate)) {
            throw new ConflictException("An ambulance with plateNumber '" + plate + "' already exists");
        }

        Crew crew = null;
        if (request.crewId() != null && request.crewId() > 0) {
            crew = crewRepository.findById(request.crewId())
                    .orElseThrow(() -> new ResourceNotFoundException("Crew", request.crewId()));
            if (ambulanceRepository.existsByCrewId(crew.getId())) {
                throw new ConflictException("Crew " + crew.getId() + " is already assigned to another ambulance");
            }
        }

        AmbulanceStatus initialStatus = request.status() != null ? request.status() : AmbulanceStatus.AVAILABLE;
        Ambulance ambulance = new Ambulance(
                plate,
                request.type(),
                initialStatus,
                request.baseName().trim(),
                GeoUtils.toPoint(request.latitude(), request.longitude()),
                Instant.now()
        );
        ambulance.setCrew(crew);
        return DispatchMapper.toAmbulanceResponse(ambulanceRepository.save(ambulance));
    }

    public AmbulanceResponse update(Long id, AmbulanceRequest request) {
        Ambulance ambulance = getAmbulance(id);
        String plate = request.plateNumber().trim().toUpperCase();

        ambulanceRepository.findByPlateNumberIgnoreCase(plate).ifPresent(existing -> {
            if (!existing.getId().equals(id)) {
                throw new ConflictException("An ambulance with plateNumber '" + plate + "' already exists");
            }
        });

        if (request.status() != null && request.status() != ambulance.getStatus()) {
            validateStatusChange(ambulance, request.status());
            ambulance.setStatus(request.status());
        }

        if (request.crewId() != null) {
            if (request.crewId() <= 0) {
                if (ambulance.getStatus() == AmbulanceStatus.BUSY) {
                    throw new ConflictException("Cannot remove crew from a BUSY ambulance");
                }
                ambulance.setCrew(null);
            } else {
                Crew crew = crewRepository.findById(request.crewId())
                        .orElseThrow(() -> new ResourceNotFoundException("Crew", request.crewId()));
                if (ambulanceRepository.existsByCrewIdAndIdNot(crew.getId(), id)) {
                    throw new ConflictException("Crew " + crew.getId() + " is already assigned to another ambulance");
                }
                ambulance.setCrew(crew);
            }
        }

        ambulance.setPlateNumber(plate);
        ambulance.setType(request.type());
        ambulance.setBaseName(request.baseName().trim());
        ambulance.setLocation(GeoUtils.toPoint(request.latitude(), request.longitude()));
        ambulance.setLastPositionAt(Instant.now());
        return DispatchMapper.toAmbulanceResponse(ambulanceRepository.save(ambulance));
    }

    public AmbulanceResponse updateStatus(Long id, AmbulanceStatus newStatus) {
        Ambulance ambulance = getAmbulance(id);
        validateStatusChange(ambulance, newStatus);
        ambulance.setStatus(newStatus);
        return DispatchMapper.toAmbulanceResponse(ambulanceRepository.save(ambulance));
    }

    public AmbulanceResponse updateLocation(Long id, LocationUpdateRequest request) {
        Ambulance ambulance = getAmbulance(id);
        ambulance.setLocation(GeoUtils.toPoint(request.latitude(), request.longitude()));
        ambulance.setLastPositionAt(Instant.now());
        ambulanceRepository.save(ambulance);

        dispatchRepository.findFirstByAmbulanceIdAndStatusInOrderByAssignedAtDesc(id, ACTIVE_DISPATCH_STATUSES)
                .ifPresent(d -> refreshActiveDispatchEta(d, request.latitude(), request.longitude()));

        return DispatchMapper.toAmbulanceResponse(ambulance);
    }

    public void delete(Long id) {
        Ambulance ambulance = getAmbulance(id);
        if (ambulance.getStatus() == AmbulanceStatus.BUSY) {
            throw new ConflictException("Cannot delete BUSY ambulance " + id);
        }
        if (dispatchRepository.existsByAmbulanceId(id)) {
            throw new ConflictException("Cannot delete ambulance " + id + " because it has dispatch history");
        }
        ambulanceRepository.delete(ambulance);
    }

    @Transactional(readOnly = true)
    public Ambulance getAmbulance(Long id) {
        return ambulanceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance", id));
    }

    private void validateStatusChange(Ambulance ambulance, AmbulanceStatus newStatus) {
        if (ambulance.getStatus() == AmbulanceStatus.BUSY && newStatus != AmbulanceStatus.BUSY) {
            boolean hasActive = dispatchRepository
                    .findFirstByAmbulanceIdAndStatusInOrderByAssignedAtDesc(ambulance.getId(), ACTIVE_DISPATCH_STATUSES)
                    .isPresent();
            if (hasActive) {
                throw new ConflictException("Ambulance " + ambulance.getId()
                        + " is currently assigned to an active dispatch and cannot change status to " + newStatus);
            }
        }
    }

    private void refreshActiveDispatchEta(Dispatch dispatch, double lat, double lng) {
        if (dispatch.getStatus() == DispatchStatus.ASSIGNED || dispatch.getStatus() == DispatchStatus.EN_ROUTE) {
            double dist = GeoUtils.distanceKm(lat, lng, dispatch.getPickupLat(), dispatch.getPickupLng());
            dispatch.setDistanceToPatientKm(dist);
            dispatch.setEtaToPatientMinutes(GeoUtils.estimateEtaMinutes(dist));
            dispatchRepository.save(dispatch);
        } else if (dispatch.getStatus() == DispatchStatus.TRANSPORTING
                && dispatch.getHospitalLat() != null && dispatch.getHospitalLng() != null) {
            double dist = GeoUtils.distanceKm(lat, lng, dispatch.getHospitalLat(), dispatch.getHospitalLng());
            dispatch.setDistanceToHospitalKm(dist);
            dispatch.setEtaToHospitalMinutes(GeoUtils.estimateEtaMinutes(dist));
            dispatchRepository.save(dispatch);
        }
    }
}
