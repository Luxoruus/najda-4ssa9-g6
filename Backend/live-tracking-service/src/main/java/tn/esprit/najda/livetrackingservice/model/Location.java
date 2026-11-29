package tn.esprit.najda.livetrackingservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.mongodb.core.geo.GeoJsonPoint;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Location {

    private double latitude;
    private double longitude;
    private Instant timestamp;

    public GeoJsonPoint toGeoJsonPoint() {
        // GeoJSON standard: [longitude, latitude]
        return new GeoJsonPoint(this.longitude, this.latitude);
    }
}