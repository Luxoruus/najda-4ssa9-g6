package tn.esprit.najda.livetrackingservice.model;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Document(collection = "location_history")
public class LocationHistoryPoint {

    @Id
    private String id;

    @Indexed
    private String entityId;

    private TrackedEntityType entityType;

    @Indexed
    private String incidentId;

    private Location location;
    private double speed;
    private double heading;

    @Indexed(expireAfter = "7d")
    private Instant recordedAt;
}