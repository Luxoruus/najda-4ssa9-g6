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
@Document(collection = "patient_trackers")
public class PatientTracker {

    @Id
    private String patientId;

    @Indexed
    private String deviceId;

    private Location lastKnownLocation;

    @GeoSpatialIndexed(type = GeoSpatialIndexType.GEO_2DSPHERE)
    private GeoJsonPoint geoLocation;

    private Instant lastUpdatedAt;

    public void updateLocation(Location loc) {
        Instant now = loc.getTimestamp() != null ? loc.getTimestamp() : Instant.now();
        loc.setTimestamp(now);
        this.lastKnownLocation = loc;
        this.geoLocation = loc.toGeoJsonPoint();
        this.lastUpdatedAt = now;
    }
}