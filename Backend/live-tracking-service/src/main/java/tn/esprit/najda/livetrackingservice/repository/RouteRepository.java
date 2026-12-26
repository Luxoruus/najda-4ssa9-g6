package tn.esprit.najda.livetrackingservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.najda.livetrackingservice.model.Route;

import java.util.List;
import java.util.Optional;

public interface RouteRepository extends MongoRepository<Route, String> {

    List<Route> findByIncidentId(String incidentId);

    Optional<Route> findFirstByAmbulanceIdOrderByUpdatedAtDesc(String ambulanceId);
}