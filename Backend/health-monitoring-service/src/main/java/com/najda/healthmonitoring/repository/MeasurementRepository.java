package com.najda.healthmonitoring.repository;

import com.najda.healthmonitoring.entity.Measurement;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface MeasurementRepository extends MongoRepository<Measurement, String> {

    Optional<Measurement> findByDeviceIdAndTimestamp(String deviceId, Instant timestamp);

    List<Measurement> findByPatientIdAndTimestampBetweenOrderByTimestampDesc(Long patientId, Instant from, Instant to);

    Optional<Measurement> findFirstByPatientIdOrderByTimestampDesc(Long patientId);

    List<Measurement> findTop3ByPatientIdOrderByTimestampDesc(Long patientId);
}
