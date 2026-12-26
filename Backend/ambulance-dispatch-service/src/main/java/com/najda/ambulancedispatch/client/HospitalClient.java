package com.najda.ambulancedispatch.client;

import com.najda.ambulancedispatch.client.dto.NearestHospitalResponse;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.List;

@FeignClient(name = "hospital-service", url = "${najda.services.hospital-url:}")
public interface HospitalClient {

    @GetMapping("/api/hospitals")
    List<NearestHospitalResponse> getAllHospitals();

    @GetMapping("/api/hospitals/nearest")
    NearestHospitalResponse nearest(
            @RequestParam("lat") double lat,
            @RequestParam("lng") double lng,
            @RequestParam(value = "specialty", required = false) String specialty);

    @GetMapping("/api/hospitals/{id}")
    NearestHospitalResponse getHospitalById(@PathVariable("id") Long id);
}
