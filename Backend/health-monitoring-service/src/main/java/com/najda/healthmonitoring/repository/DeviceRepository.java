package com.najda.healthmonitoring.repository;

import com.najda.healthmonitoring.entity.Device;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;

public interface DeviceRepository extends MongoRepository<Device, String> {

    List<Device> findByPatientId(Long patientId);

    boolean existsBySerialNumber(String serialNumber);
}
