package tn.esprit.najda.livetrackingservice.controller;

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import tn.esprit.najda.livetrackingservice.dto.UpdateAmbulanceLocationRequest;
import tn.esprit.najda.livetrackingservice.service.GpsSimulationService;
import tn.esprit.najda.livetrackingservice.service.TrackingService;

import java.time.Instant;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

class TrackingControllerTest {

    @Test
    void manualPosition_stopsTheSimulationFirst() {
        TrackingService tracking = mock(TrackingService.class);
        GpsSimulationService simulation = mock(GpsSimulationService.class);
        UpdateAmbulanceLocationRequest request =
                new UpdateAmbulanceLocationRequest(36.8, 10.18, 0.0, 0.0, Instant.now());

        new TrackingController(tracking, simulation).updateAmbulanceLocation("1", request);

        InOrder order = inOrder(simulation, tracking);
        order.verify(simulation).stopSimulation("1");
        order.verify(tracking).updateAmbulanceLocation("1", request);
    }
}
