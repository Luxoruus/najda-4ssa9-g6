package tn.esprit.najda.livetrackingservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexType;
import org.springframework.data.mongodb.core.index.GeoSpatialIndexed;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "ambulance_trackers")
public class AmbulanceTracker {

    @Id
    private String ambulanceId;

    private Location currentLocation;

    @GeoSpatialIndexed(type = GeoSpatialIndexType.GEO_2DSPHERE)
    private GeoJsonPoint geoLocation;

    private double speed;
    private double heading;

    private String destinationId;
    private Location destinationLocation;
    private TargetType targetType;

    @Indexed
    private String activeIncidentId;

    @Indexed
    private String activeDispatchId;

    private String hospitalId;
    private String currentRouteId;
    private Integer lastEstimatedEtaSeconds;

    private boolean trackingActive;
    private boolean arrivalNotified;
    private Instant lastUpdatedAt;

    public void updateLocation(Location loc) {
        Instant now = loc.getTimestamp() != null ? loc.getTimestamp() : Instant.now();
        loc.setTimestamp(now);
        this.currentLocation = loc;
        this.geoLocation = loc.toGeoJsonPoint();
        this.lastUpdatedAt = now;
    }
}