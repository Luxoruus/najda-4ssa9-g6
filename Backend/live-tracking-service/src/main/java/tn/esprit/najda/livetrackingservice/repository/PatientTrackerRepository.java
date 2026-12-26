package tn.esprit.najda.livetrackingservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.najda.livetrackingservice.model.PatientTracker;

import java.util.Optional;

public interface PatientTrackerRepository extends MongoRepository<PatientTracker, String> {

    Optional<PatientTracker> findByDeviceId(String deviceId);
}