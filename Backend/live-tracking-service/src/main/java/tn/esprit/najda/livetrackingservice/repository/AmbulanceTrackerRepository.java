package tn.esprit.najda.livetrackingservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.najda.livetrackingservice.model.AmbulanceTracker;

import java.util.List;
import java.util.Optional;

public interface AmbulanceTrackerRepository extends MongoRepository<AmbulanceTracker, String> {

    Optional<AmbulanceTracker> findByActiveIncidentId(String incidentId);

    Optional<AmbulanceTracker> findByActiveDispatchId(String dispatchId);

    List<AmbulanceTracker> findAllByActiveDispatchId(String dispatchId);

    List<AmbulanceTracker> findByTrackingActiveTrue();
}