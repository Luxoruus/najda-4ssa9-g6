package tn.esprit.najda.livetrackingservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "routes")
public class Route {

    private static final double DEFAULT_URBAN_SPEED_MPS = 12.5; // ~45 km/h

    @Id
    private String routeId;

    @Indexed
    private String incidentId;

    @Indexed
    private String ambulanceId;

    private Location origin;
    private Location destination;

    @Builder.Default
    private List<Location> pathPoints = new ArrayList<>();

    private double distanceInMeters;
    private int estimatedTimeInSeconds;

    private String provider; // "OSRM" or "HAVERSINE_FALLBACK"
    private Instant createdAt;
    private Instant updatedAt;

    public void refreshETA() {
        refreshETA(this.distanceInMeters, DEFAULT_URBAN_SPEED_MPS);
    }

    public void refreshETA(double remainingDistanceMeters, double speedMetersPerSecond) {
        double effectiveSpeed = speedMetersPerSecond > 1.0 ? speedMetersPerSecond : DEFAULT_URBAN_SPEED_MPS;
        this.distanceInMeters = Math.max(0.0, remainingDistanceMeters);
        this.estimatedTimeInSeconds = (int) Math.ceil(this.distanceInMeters / effectiveSpeed);
        this.updatedAt = Instant.now();
    }
}