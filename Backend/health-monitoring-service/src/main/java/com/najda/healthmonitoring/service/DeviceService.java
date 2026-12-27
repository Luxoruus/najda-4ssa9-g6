package com.najda.healthmonitoring.service;

import com.najda.healthmonitoring.dto.DeviceRequest;
import com.najda.healthmonitoring.entity.Device;
import com.najda.healthmonitoring.exception.ConflictException;
import com.najda.healthmonitoring.exception.ResourceNotFoundException;
import com.najda.healthmonitoring.repository.DeviceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DeviceService {

    private final DeviceRepository deviceRepository;
    private final PatientVerifier patientVerifier;

    public Device create(DeviceRequest request) {
        if (deviceRepository.existsBySerialNumber(request.serialNumber())) {
            throw new ConflictException("Un appareil avec le numéro de série " + request.serialNumber() + " existe déjà");
        }
        // Appel synchrone au Patient Service (404 si la personne n'existe pas)
        patientVerifier.verifyExists(request.patientId());
        Device device = Device.builder()
                .serialNumber(request.serialNumber())
                .patientId(request.patientId())
                .type(request.type())
                .active(true)
                .registeredAt(Instant.now())
                .build();
        return deviceRepository.save(device);
    }

    public List<Device> findAll(Long patientId) {
        return patientId == null ? deviceRepository.findAll() : deviceRepository.findByPatientId(patientId);
    }

    public Device findById(String id) {
        return deviceRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Appareil introuvable : " + id));
    }

    public Device update(String id, DeviceRequest request) {
        Device device = findById(id);
        if (!device.getSerialNumber().equals(request.serialNumber())
                && deviceRepository.existsBySerialNumber(request.serialNumber())) {
            throw new ConflictException("Un appareil avec le numéro de série " + request.serialNumber() + " existe déjà");
        }
        if (!request.patientId().equals(device.getPatientId())) {
            patientVerifier.verifyExists(request.patientId());
        }
        device.setSerialNumber(request.serialNumber());
        device.setPatientId(request.patientId());
        device.setType(request.type());
        return deviceRepository.save(device);
    }

    public Device updateStatus(String id, boolean active) {
        Device device = findById(id);
        device.setActive(active);
        return deviceRepository.save(device);
    }

    public void delete(String id) {
        deviceRepository.delete(findById(id));
    }
}
