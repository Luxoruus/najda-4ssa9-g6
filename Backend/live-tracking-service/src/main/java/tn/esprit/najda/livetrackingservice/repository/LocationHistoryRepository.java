package tn.esprit.najda.livetrackingservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.najda.livetrackingservice.model.LocationHistoryPoint;

import java.util.List;

public interface LocationHistoryRepository extends MongoRepository<LocationHistoryPoint, String> {

    List<LocationHistoryPoint> findByEntityIdAndIncidentIdOrderByRecordedAtAsc(String entityId, String incidentId);
}