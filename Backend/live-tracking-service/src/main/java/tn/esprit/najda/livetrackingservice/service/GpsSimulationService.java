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
    private final ConcurrentHashMap<String, Simulation> activeSimulations = new ConcurrentHashMap<>();

    /** Manual simulator: the ambulance starts moving at once. */
    public RouteResponse startSimulation(SimulateRouteRequest request) {
        return startSimulation(request, 0L);
    }

    /** The new route is tracked and visible at once; the first movement waits {@code startDelayMs}. */
    public RouteResponse startSimulation(SimulateRouteRequest request, long startDelayMs) {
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

        trackingService.startSimulatedTracking(
                request.ambulanceId(),
                request.incidentId(),
                request.destinationId(),
                request.targetType(),
                origin,
                destination
        );

        Route route = routeCalculationService.generateRoute(
                origin, destination, request.incidentId(), request.ambulanceId()
        );

        List<Location> waypoints = endingAt(
                downsampleWaypoints(route.getPathPoints(), MAX_DEMO_STEPS), destination);
        long intervalMs = request.stepIntervalMs() != null ? request.stepIntervalMs() : 1000L;
        double speedMps = request.speedMps() != null ? request.speedMps() : 15.0;

        AtomicInteger index = new AtomicInteger(0);
        Simulation simulation = new Simulation();
        Runnable tick = () -> {
            synchronized (simulation) {
                if (simulation.cancelled) {
                    return;
                }
                try {
                    int i = index.getAndIncrement();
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
                        finish(request.ambulanceId(), simulation);
                    }
                } catch (Exception ex) {
                    log.error("Simulation tick failed for ambulance {}: {}", request.ambulanceId(), ex.getMessage());
                    finish(request.ambulanceId(), simulation);
                }
            }
        };

        // the lock keeps the first tick back until the future can be cancelled
        synchronized (simulation) {
            simulation.future = executor.scheduleAtFixedRate(tick, startDelayMs, intervalMs, TimeUnit.MILLISECONDS);
        }
        Simulation replaced = activeSimulations.put(request.ambulanceId(), simulation);
        if (replaced != null) {
            replaced.cancel();
        }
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

    /** Once this returns, the stopped simulation no longer writes any position. */
    public boolean stopSimulation(String ambulanceId) {
        Simulation existing = activeSimulations.remove(ambulanceId);
        if (existing != null) {
            existing.cancel();
            log.info("Stopped GPS simulation for ambulance={}", ambulanceId);
            return true;
        }
        return false;
    }

    /** End of its own run: a simulation started in the meantime is left alone. */
    private void finish(String ambulanceId, Simulation simulation) {
        activeSimulations.remove(ambulanceId, simulation);
        simulation.cancel();
    }

    /**
     * The route provider snaps to the road network and may stop further than the arrival radius
     * from the saved destination: the last step is always the destination itself.
     */
    private List<Location> endingAt(List<Location> waypoints, Location destination) {
        List<Location> complete = new ArrayList<>(waypoints);
        Location last = complete.isEmpty() ? null : complete.get(complete.size() - 1);
        if (last == null || last.getLatitude() != destination.getLatitude()
                || last.getLongitude() != destination.getLongitude()) {
            complete.add(destination);
        }
        return complete;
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
        activeSimulations.values().forEach(Simulation::cancel);
        executor.shutdownNow();
    }

    private static final class Simulation {
        private ScheduledFuture<?> future;
        private boolean cancelled;

        synchronized void cancel() {
            cancelled = true;
            if (future != null) {
                future.cancel(false);
            }
        }
    }
}
