package com.najda.incident.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import com.najda.incident.dto.AmbulanceLocation;

/** Live Tracking indisponible : la fiche s'affiche sans position en direct. */
@Component
public class LiveTrackingClientFallback implements LiveTrackingClient {

    private static final Logger log = LoggerFactory.getLogger(LiveTrackingClientFallback.class);

    @Override
    public AmbulanceLocation getAmbulanceLocation(Long ambulanceId) {
        log.warn("Live Tracking indisponible : position de l'ambulance {} non affichee", ambulanceId);
        return null;
    }
}
