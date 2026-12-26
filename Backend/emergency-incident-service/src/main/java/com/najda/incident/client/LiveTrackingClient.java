package com.najda.incident.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import com.najda.incident.dto.AmbulanceLocation;

/** Appel synchrone vers Live Tracking pour afficher la position de l'ambulance dans la fiche. */
@FeignClient(name = "live-tracking-service", fallback = LiveTrackingClientFallback.class)
public interface LiveTrackingClient {

    @GetMapping("/api/v1/tracking/ambulances/{id}/location")
    AmbulanceLocation getAmbulanceLocation(@PathVariable("id") Long ambulanceId);
}
