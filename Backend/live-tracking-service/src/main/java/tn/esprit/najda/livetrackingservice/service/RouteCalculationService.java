package tn.esprit.najda.livetrackingservice.service;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tn.esprit.najda.livetrackingservice.model.Location;
import tn.esprit.najda.livetrackingservice.model.Route;
import tn.esprit.najda.livetrackingservice.repository.RouteRepository;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Slf4j
@Service
public class RouteCalculationService {

    private static final double URBAN_ROAD_FACTOR = 1.3;
    private static final double DEFAULT_URBAN_SPEED_MPS = 12.5; // 45 km/h

    private final RouteRepository routeRepository;
    private final RestClient restClient;

    public RouteCalculationService(
            RouteRepository routeRepository,
            @Value("${tracking.osrm.base-url:https://router.project-osrm.org}") String osrmBaseUrl
    ) {
        this.routeRepository = routeRepository;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.restClient = RestClient.builder()
                .baseUrl(osrmBaseUrl)
                .requestFactory(factory)
                .build();
    }

    public Route generateRoute(Location origin, Location destination, String incidentId, String ambulanceId) {
        Instant now = Instant.now();
        origin.setTimestamp(now);
        destination.setTimestamp(now);

        Route route = tryOsrmRoute(origin, destination, incidentId, ambulanceId, now);
        if (route == null) {
            route = buildHaversineFallback(origin, destination, incidentId, ambulanceId, now);
        }
        return routeRepository.save(route);
    }

    private Route tryOsrmRoute(Location origin, Location destination, String incidentId, String ambulanceId, Instant now) {
        try {
            String coords = String.format(Locale.US, "%f,%f;%f,%f",
                    origin.getLongitude(), origin.getLatitude(),
                    destination.getLongitude(), destination.getLatitude());

            OsrmResponse response = restClient.get()
                    .uri("/route/v1/driving/{coords}?overview=full&geometries=geojson", coords)
                    .retrieve()
                    .body(OsrmResponse.class);

            if (response == null || response.routes() == null || response.routes().isEmpty()) {
                return null;
            }

            OsrmRoute first = response.routes().get(0);
            List<Location> pathPoints = new ArrayList<>();
            if (first.geometry() != null && first.geometry().coordinates() != null) {
                for (List<Double> pt : first.geometry().coordinates()) {
                    if (pt.size() >= 2) {
                        // OSRM GeoJSON returns [longitude, latitude]
                        pathPoints.add(Location.builder()
                                .longitude(pt.get(0))
                                .latitude(pt.get(1))
                                .timestamp(now)
                                .build());
                    }
                }
            }

            return Route.builder()
                    .routeId(UUID.randomUUID().toString())
                    .incidentId(incidentId)
                    .ambulanceId(ambulanceId)
                    .origin(origin)
                    .destination(destination)
                    .pathPoints(pathPoints)
                    .distanceInMeters(Math.round(first.distance() * 10.0) / 10.0)
                    .estimatedTimeInSeconds((int) Math.ceil(first.duration()))
                    .provider("OSRM")
                    .createdAt(now)
                    .updatedAt(now)
                    .build();
        } catch (Exception ex) {
            log.warn("OSRM route lookup failed ({}); falling back to Haversine estimation", ex.getMessage());
            return null;
        }
    }

    private Route buildHaversineFallback(Location origin, Location destination, String incidentId, String ambulanceId, Instant now) {
        double straightLine = GeoMath.haversineMeters(
                origin.getLatitude(), origin.getLongitude(),
                destination.getLatitude(), destination.getLongitude()
        );
        double estimatedRoadMeters = Math.round(straightLine * URBAN_ROAD_FACTOR * 10.0) / 10.0;
        int etaSeconds = (int) Math.ceil(estimatedRoadMeters / DEFAULT_URBAN_SPEED_MPS);

        List<Location> interpolated = new ArrayList<>();
        int segments = 8;
        for (int i = 0; i <= segments; i++) {
            double ratio = (double) i / segments;
            interpolated.add(Location.builder()
                    .latitude(origin.getLatitude() + (destination.getLatitude() - origin.getLatitude()) * ratio)
                    .longitude(origin.getLongitude() + (destination.getLongitude() - origin.getLongitude()) * ratio)
                    .timestamp(now)
                    .build());
        }

        return Route.builder()
                .routeId(UUID.randomUUID().toString())
                .incidentId(incidentId)
                .ambulanceId(ambulanceId)
                .origin(origin)
                .destination(destination)
                .pathPoints(interpolated)
                .distanceInMeters(estimatedRoadMeters)
                .estimatedTimeInSeconds(etaSeconds)
                .provider("HAVERSINE_FALLBACK")
                .createdAt(now)
                .updatedAt(now)
                .build();
    }

    private record OsrmResponse(String code, List<OsrmRoute> routes) {}
    private record OsrmRoute(double distance, double duration, OsrmGeometry geometry) {}
    private record OsrmGeometry(String type, List<List<Double>> coordinates) {}
}