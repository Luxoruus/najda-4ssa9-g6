package tn.esprit.najda.livetrackingservice.repository;

import org.springframework.data.mongodb.repository.MongoRepository;
import tn.esprit.najda.livetrackingservice.model.ProcessedEvent;

public interface ProcessedEventRepository extends MongoRepository<ProcessedEvent, String> {
}