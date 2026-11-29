package tn.esprit.najda.livetrackingservice.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.geo.GeoResult;
import org.springframework.data.geo.GeoResults;
import org.springframework.data.geo.Metrics;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.query.NearQuery;
import org.springframework.stereotype.Service;
import tn.esprit.najda.livetrackingservice.dto.*;
import tn.esprit.najda.livetrackingservice.exception.ResourceNotFoundException;
import tn.esprit.najda.livetrackingservice.model.*;
import tn.esprit.najda.livetrackingservice.repository.AmbulanceTrackerRepository;
import tn.esprit.najda.livetrackingservice.repository.LocationHistoryRepository;
import tn.esprit.najda.livetrackingservice.repository.PatientTrackerRepository;
import tn.esprit.najda.livetrackingservice.websocket.LiveTrackingWebSocketHandler;
import tn.esprit.najda.livetrackingservice.messaging.TrackingEventPublisher;

import java.time.Instant;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrackingService {

    private static final double DEFAULT_URBAN_SPEED_MPS = 12.5; // ~45 km/h

    private final AmbulanceTrackerRepository ambulanceTrackerRepository;
    private final PatientTrackerRepository patientTrackerRepository;
    private final LocationHistoryRepository locationHistoryRepository;
    private final RouteCalculationService routeCalculationService;
    private final LiveTrackingWebSocketHandler webSocketHandler;
    private final MongoTemplate mongoTemplate;
    private final TrackingEventPublisher eventPublisher;

    @Value("${tracking.geofence.arrival-radius-meters:50.0}")
    private double arrivalRadiusMeters;

    @Value("${tracking.eta.significant-change-seconds:60}")
    private int significantEtaChangeSeconds;

    public AmbulanceLocationResponse getAmbulanceLocation(String ambulanceId) {
        AmbulanceTracker tracker = ambulanceTrackerRepository.findById(ambulanceId)
                .orElseThrow(() -> new ResourceNotFoundException("Ambulance tracker not found: " + ambulanceId));
        return toAmbulanceResponse(tracker);
    }

    public List<NearestAmbulanceResponse> calculateNearestAmbulances(
            double latitude, double longitude, double radiusMeters, int limit
    ) {
        GeoJsonPoint origin = new GeoJsonPoint(longitude, latitude);
        NearQuery nearQuery = NearQuery.near(origin, Metrics.KILOMETERS)
                .maxDistance(radiusMeters / 1000.0)
                .limit(limit);

        GeoResults<AmbulanceTracker> results = mongoTemplate.geoNear(nearQuery, AmbulanceTracker.class);
        return results.getContent().stream()
                .map(this::toNearestResponse)
                .toList();
    }

    public RouteResponse calculateRoute(RouteCalculationRequest request) {
        Location origin = Location.builder()
                .latitude(request.origin().latitude())
                .longitude(request.origin().longitude())
                .build();
        Location destination = Location.builder()
                .latitude(request.destination().latitude())
                .longitude(request.destination().longitude())
                .build();

        Route route = routeCalculationService.generateRoute(
                origin, destination, request.incidentId(), request.ambulanceId()
        );
        return toRouteResponse(route);
    }

    public AmbulanceTracker startMissionTracking(
            String ambulanceId,
            String incidentId,
            String dispatchId,
            String destinationId,
            String hospitalId,
            Location origin,
            Location destination
    ) {
        AmbulanceTracker tracker = ambulanceTrackerRepository.findById(ambulanceId)
                .orElseGet(() -> AmbulanceTracker.builder().ambulanceId(ambulanceId).build());

        if (origin != null) {
            tracker.updateLocation(origin);
        }

        tracker.setActiveIncidentId(incidentId);
        tracker.setActiveDispatchId(dispatchId);
        tracker.setDestinationId(destinationId);
        tracker.setHospitalId(hospitalId);
        tracker.setDestinationLocation(destination);
        tracker.setTrackingActive(true);
        tracker.setArrivalNotified(false);

        if (tracker.getCurrentLocation() != null && destination != null) {
            Route route = routeCalculationService.generateRoute(
                    tracker.getCurrentLocation(), destination, incidentId, ambulanceId
            );
            tracker.setCurrentRouteId(route.getRouteId());
            tracker.setLastEstimatedEtaSeconds(route.getEstimatedTimeInSeconds());
        }

        return ambulanceTrackerRepository.save(tracker);
    }

    public void stopMissionTrackingByIncident(String incidentId) {
        ambulanceTrackerRepository.findByActiveIncidentId(incidentId).ifPresent(this::clearMissionState);
    }

    public void stopMissionTrackingByDispatch(String dispatchId) {
        ambulanceTrackerRepository.findByActiveDispatchId(dispatchId).ifPresent(this::clearMissionState);
    }

    private void clearMissionState(AmbulanceTracker tracker) {
        tracker.setTrackingActive(false);
        tracker.setActiveIncidentId(null);
        tracker.setActiveDispatchId(null);
        tracker.setDestinationId(null);
        tracker.setDestinationLocation(null);
        tracker.setHospitalId(null);
        tracker.setCurrentRouteId(null);
        tracker.setLastEstimatedEtaSeconds(null);
        tracker.setArrivalNotified(false);
        ambulanceTrackerRepository.save(tracker);
    }

    public AmbulanceLocationResponse updateAmbulanceLocation(String ambulanceId, UpdateAmbulanceLocationRequest request) {
        AmbulanceTracker tracker = ambulanceTrackerRepository.findById(ambulanceId)
                .orElseGet(() -> AmbulanceTracker.builder().ambulanceId(ambulanceId).build());

        Location location = Location.builder()
                .latitude(request.latitude())
                .longitude(request.longitude())
                .timestamp(request.timestamp() != null ? request.timestamp() : Instant.now())
                .build();

        tracker.updateLocation(location);
        if (request.speed() != null) {
            tracker.setSpeed(request.speed());
        }
        if (request.heading() != null) {
            tracker.setHeading(request.heading());
        }

        boolean justArrived = false;
        boolean etaChangedSignificantly = false;

        if (tracker.isTrackingActive() && tracker.getDestinationLocation() != null) {
            double remainingMeters = GeoMath.haversineMeters(
                    location.getLatitude(), location.getLongitude(),
                    tracker.getDestinationLocation().getLatitude(),
                    tracker.getDestinationLocation().getLongitude()
            );

            if (remainingMeters <= arrivalRadiusMeters && !tracker.isArrivalNotified()) {
                justArrived = true;
                tracker.setArrivalNotified(true);
                tracker.setLastEstimatedEtaSeconds(0);
                log.info("Ambulance {} arrived within {}m of destination (incident={})",
                        ambulanceId, Math.round(remainingMeters), tracker.getActiveIncidentId());
            } else if (!tracker.isArrivalNotified()) {
                double effectiveSpeed = tracker.getSpeed() > 1.0 ? tracker.getSpeed() : DEFAULT_URBAN_SPEED_MPS;
                int newEtaSeconds = (int) Math.ceil(remainingMeters / effectiveSpeed);
                Integer previousEta = tracker.getLastEstimatedEtaSeconds();

                if (previousEta == null || Math.abs(newEtaSeconds - previousEta) >= significantEtaChangeSeconds) {
                    etaChangedSignificantly = true;
                    tracker.setLastEstimatedEtaSeconds(newEtaSeconds);
                }
            }
        }

        AmbulanceTracker saved = ambulanceTrackerRepository.save(tracker);

        locationHistoryRepository.save(LocationHistoryPoint.builder()
                .entityId(ambulanceId)
                .entityType(TrackedEntityType.AMBULANCE)
                .incidentId(saved.getActiveIncidentId())
                .location(location)
                .speed(saved.getSpeed())
                .heading(saved.getHeading())
                .recordedAt(saved.getLastUpdatedAt())
                .build());

        String messageType = justArrived
                ? "ARRIVED"
                : (etaChangedSignificantly ? "ETA_UPDATED" : "LOCATION_UPDATE");

        webSocketHandler.broadcastUpdate(new TrackingUpdateMessage(
                messageType,
                TrackedEntityType.AMBULANCE.name(),
                saved.getAmbulanceId(),
                saved.getActiveIncidentId(),
                saved.getActiveDispatchId(),
                saved.getCurrentLocation().getLatitude(),
                saved.getCurrentLocation().getLongitude(),
                saved.getSpeed(),
                saved.getHeading(),
                saved.getLastEstimatedEtaSeconds(),
                justArrived,
                saved.getLastUpdatedAt()
        ));

        eventPublisher.publishPositionUpdated(saved);
        if (etaChangedSignificantly) {
            eventPublisher.publishEtaUpdated(saved);
        }
        if (justArrived) {
            eventPublisher.publishAmbulanceArrived(saved);
        }

        return toAmbulanceResponse(saved);
    }

    public PatientLocationResponse getPatientLocation(String patientId) {
        PatientTracker tracker = patientTrackerRepository.findById(patientId)
                .orElseThrow(() -> new ResourceNotFoundException("Patient tracker not found: " + patientId));
        return toPatientResponse(tracker);
    }

    public PatientLocationResponse updatePatientLocation(String patientId, UpdatePatientLocationRequest request) {
        PatientTracker tracker = patientTrackerRepository.findById(patientId)
                .orElseGet(() -> PatientTracker.builder().patientId(patientId).build());

        if (request.deviceId() != null) {
            tracker.setDeviceId(request.deviceId());
        }

        Location location = Location.builder()
                .latitude(request.latitude())
                .longitude(request.longitude())
                .timestamp(request.timestamp() != null ? request.timestamp() : Instant.now())
                .build();

        tracker.updateLocation(location);
        PatientTracker saved = patientTrackerRepository.save(tracker);

        locationHistoryRepository.save(LocationHistoryPoint.builder()
                .entityId(patientId)
                .entityType(TrackedEntityType.PATIENT)
                .location(location)
                .recordedAt(saved.getLastUpdatedAt())
                .build());

        webSocketHandler.broadcastUpdate(new TrackingUpdateMessage(
                "LOCATION_UPDATE",
                TrackedEntityType.PATIENT.name(),
                saved.getPatientId(),
                null,
                null,
                saved.getLastKnownLocation().getLatitude(),
                saved.getLastKnownLocation().getLongitude(),
                null,
                null,
                null,
                false,
                saved.getLastUpdatedAt()
        ));

        return toPatientResponse(saved);
    }

    private AmbulanceLocationResponse toAmbulanceResponse(AmbulanceTracker t) {
        return new AmbulanceLocationResponse(
                t.getAmbulanceId(),
                t.getCurrentLocation().getLatitude(),
                t.getCurrentLocation().getLongitude(),
                t.getSpeed(),
                t.getHeading(),
                t.getDestinationId(),
                t.getActiveIncidentId(),
                t.getActiveDispatchId(),
                t.getLastEstimatedEtaSeconds(),
                t.isTrackingActive(),
                t.getLastUpdatedAt()
        );
    }

    private NearestAmbulanceResponse toNearestResponse(GeoResult<AmbulanceTracker> result) {
        AmbulanceTracker t = result.getContent();
        double distanceMeters = Math.round(result.getDistance().getValue() * 1000.0 * 10.0) / 10.0;
        return new NearestAmbulanceResponse(
                t.getAmbulanceId(),
                t.getCurrentLocation().getLatitude(),
                t.getCurrentLocation().getLongitude(),
                distanceMeters,
                t.getSpeed(),
                t.getHeading(),
                t.isTrackingActive(),
                t.getLastUpdatedAt()
        );
    }

    private PatientLocationResponse toPatientResponse(PatientTracker t) {
        return new PatientLocationResponse(
                t.getPatientId(),
                t.getDeviceId(),
                t.getLastKnownLocation().getLatitude(),
                t.getLastKnownLocation().getLongitude(),
                t.getLastUpdatedAt()
        );
    }

    private RouteResponse toRouteResponse(Route r) {
        List<CoordinateDto> points = r.getPathPoints().stream()
                .map(p -> new CoordinateDto(p.getLatitude(), p.getLongitude()))
                .toList();
        return new RouteResponse(
                r.getRouteId(),
                r.getIncidentId(),
                r.getAmbulanceId(),
                new CoordinateDto(r.getOrigin().getLatitude(), r.getOrigin().getLongitude()),
                new CoordinateDto(r.getDestination().getLatitude(), r.getDestination().getLongitude()),
                points,
                r.getDistanceInMeters(),
                r.getEstimatedTimeInSeconds(),
                r.getProvider(),
                r.getUpdatedAt()
        );
    }
}