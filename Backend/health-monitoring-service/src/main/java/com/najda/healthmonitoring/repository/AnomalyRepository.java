package com.najda.healthmonitoring.repository;

import com.najda.healthmonitoring.entity.Anomaly;
import com.najda.healthmonitoring.entity.AnomalyType;
import com.najda.healthmonitoring.entity.PublishStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface AnomalyRepository extends MongoRepository<Anomaly, String> {

    List<Anomaly> findByPatientIdOrderByDetectedAtDesc(Long patientId);

    List<Anomaly> findAllByOrderByDetectedAtDesc();

    Optional<Anomaly> findFirstByPatientIdAndTypeAndDetectedAtAfterOrderByDetectedAtDesc(
            Long patientId, AnomalyType type, Instant after);

    List<Anomaly> findByPublishStatusOrderByDetectedAtAsc(PublishStatus publishStatus);

    long countByPublishStatus(PublishStatus publishStatus);
}
