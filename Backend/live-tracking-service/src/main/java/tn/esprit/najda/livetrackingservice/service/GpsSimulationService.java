package tn.esprit.najda.livetrackingservice.service;

import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tn.esprit.najda.livetrackingservice.dto.RouteResponse;
import tn.esprit.najda.livetrackingservice.dto.SimulateRouteRequest;
import tn.esprit.najda.livetrackingservice.dto.UpdateAmbulanceLocationRequest;
import tn.esprit.najda.livetrackingservice.model.Location;
import tn.esprit.najda.livetrackingservice.model.Route;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;

@Slf4j
@Service
@RequiredArgsConstructor
public class GpsSimulationService {

    private static final int MAX_DEMO_STEPS = 20;

    private final RouteCalculationService routeCalculationService;
    private final TrackingService trackingService;

    private final ScheduledExecutorService executor = Executors.newScheduledThreadPool(2);
    private final ConcurrentHashMap<String, ScheduledFuture<?>> activeSimulations = new ConcurrentHashMap<>();

    public RouteResponse startSimulation(SimulateRouteRequest request) {
        stopSimulation(request.ambulanceId());

        Location origin = Location.builder()
                .latitude(request.origin().latitude())
                .longitude(request.origin().longitude())
                .timestamp(Instant.now())
                .build();
        Location destination = Location.builder()
                .latitude(request.destination().latitude())
                .longitude(request.destination().longitude())
                .timestamp(Instant.now())
                .build();

        trackingService.startMissionTracking(
                request.ambulanceId(),
                request.incidentId(),
                null,
                request.destinationId(),
                null,
                origin,
                destination
        );

        Route route = routeCalculationService.generateRoute(
                origin, destination, request.incidentId(), request.ambulanceId()
        );

        List<Location> waypoints = downsampleWaypoints(route.getPathPoints(), MAX_DEMO_STEPS);
        long intervalMs = request.stepIntervalMs() != null ? request.stepIntervalMs() : 1000L;
        double speedMps = request.speedMps() != null ? request.speedMps() : 15.0;

        AtomicInteger index = new AtomicInteger(0);
        ScheduledFuture<?> future = executor.scheduleAtFixedRate(() -> {
            try {
                int i = index.getAndIncrement();
                if (i >= waypoints.size()) {
                    stopSimulation(request.ambulanceId());
                    return;
                }

                Location current = waypoints.get(i);
                double heading = 0.0;
                if (i + 1 < waypoints.size()) {
                    Location next = waypoints.get(i + 1);
                    heading = GeoMath.bearingDegrees(
                            current.getLatitude(), current.getLongitude(),
                            next.getLatitude(), next.getLongitude()
                    );
                }

                double stepSpeed = (i == waypoints.size() - 1) ? 0.0 : speedMps;
                trackingService.updateAmbulanceLocation(
                        request.ambulanceId(),
                        new UpdateAmbulanceLocationRequest(
                                current.getLatitude(),
                                current.getLongitude(),
                                stepSpeed,
                                heading,
                                Instant.now()
                        )
                );

                if (i == waypoints.size() - 1) {
                    stopSimulation(request.ambulanceId());
                }
            } catch (Exception ex) {
                log.error("Simulation tick failed for ambulance {}: {}", request.ambulanceId(), ex.getMessage());
                stopSimulation(request.ambulanceId());
            }
        }, 0, intervalMs, TimeUnit.MILLISECONDS);

        activeSimulations.put(request.ambulanceId(), future);
        log.info("Started GPS simulation for ambulance={} ({} waypoints, every {}ms)",
                request.ambulanceId(), waypoints.size(), intervalMs);

        return new RouteResponse(
                route.getRouteId(),
                route.getIncidentId(),
                route.getAmbulanceId(),
                request.origin(),
                request.destination(),
                waypoints.stream().map(p -> new tn.esprit.najda.livetrackingservice.dto.CoordinateDto(
                        p.getLatitude(), p.getLongitude())).toList(),
                route.getDistanceInMeters(),
                route.getEstimatedTimeInSeconds(),
                route.getProvider(),
                route.getUpdatedAt()
        );
    }

    public boolean stopSimulation(String ambulanceId) {
        ScheduledFuture<?> existing = activeSimulations.remove(ambulanceId);
        if (existing != null) {
            existing.cancel(false);
            log.info("Stopped GPS simulation for ambulance={}", ambulanceId);
            return true;
        }
        return false;
    }

    private List<Location> downsampleWaypoints(List<Location> points, int maxSteps) {
        if (points == null || points.size() <= maxSteps) {
            return points != null ? points : List.of();
        }
        List<Location> sampled = new ArrayList<>(maxSteps);
        double step = (double) (points.size() - 1) / (maxSteps - 1);
        for (int i = 0; i < maxSteps - 1; i++) {
            sampled.add(points.get((int) Math.round(i * step)));
        }
        sampled.add(points.get(points.size() - 1));
        return sampled;
    }

    @PreDestroy
    public void shutdown() {
        activeSimulations.values().forEach(f -> f.cancel(true));
        executor.shutdownNow();
    }
}