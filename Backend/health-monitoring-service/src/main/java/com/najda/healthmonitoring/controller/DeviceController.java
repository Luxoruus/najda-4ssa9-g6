package com.najda.healthmonitoring.controller;

import com.najda.healthmonitoring.dto.DeviceRequest;
import com.najda.healthmonitoring.dto.DeviceStatusRequest;
import com.najda.healthmonitoring.entity.Device;
import com.najda.healthmonitoring.service.DeviceService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/devices")
@RequiredArgsConstructor
public class DeviceController {

    private final DeviceService deviceService;

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Device create(@Valid @RequestBody DeviceRequest request) {
        return deviceService.create(request);
    }

    @GetMapping
    public List<Device> findAll(@RequestParam(required = false) Long patientId) {
        return deviceService.findAll(patientId);
    }

    @GetMapping("/{id}")
    public Device findById(@PathVariable String id) {
        return deviceService.findById(id);
    }

    @PutMapping("/{id}")
    public Device update(@PathVariable String id, @Valid @RequestBody DeviceRequest request) {
        return deviceService.update(id, request);
    }

    @PatchMapping("/{id}/status")
    public Device updateStatus(@PathVariable String id, @Valid @RequestBody DeviceStatusRequest request) {
        return deviceService.updateStatus(id, request.active());
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        deviceService.delete(id);
    }
}
