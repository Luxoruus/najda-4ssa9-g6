package com.najda.healthmonitoring.repository;

import com.najda.healthmonitoring.entity.VitalThreshold;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface VitalThresholdRepository extends MongoRepository<VitalThreshold, Long> {
}
