package tn.esprit.najda.livetrackingservice.service;

import org.junit.jupiter.api.Test;
import tn.esprit.najda.livetrackingservice.dto.CoordinateDto;
import tn.esprit.najda.livetrackingservice.dto.SimulateRouteRequest;
import tn.esprit.najda.livetrackingservice.model.Route;
import tn.esprit.najda.livetrackingservice.model.TargetType;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.*;

class GpsSimulationServiceTest {

    @Test
    void startSimulation_usesMissionPreservingStart() {
        RouteCalculationService routes = mock(RouteCalculationService.class);
        TrackingService tracking = mock(TrackingService.class);
        when(routes.generateRoute(any(), any(), any(), any()))
                .thenReturn(Route.builder().pathPoints(List.of()).build());
        GpsSimulationService simulation = new GpsSimulationService(routes, tracking);

        simulation.startSimulation(new SimulateRouteRequest(
                "1", null, null,
                new CoordinateDto(36.85, 10.32), new CoordinateDto(36.84, 10.32),
                null, null, null));
        simulation.shutdown();

        verify(tracking).startSimulatedTracking(eq("1"), isNull(), isNull(), isNull(), any(), any());
        verify(tracking, never()).startMissionTracking(any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void startSimulation_forwardsRequestedLeg() {
        RouteCalculationService routes = mock(RouteCalculationService.class);
        TrackingService tracking = mock(TrackingService.class);
        when(routes.generateRoute(any(), any(), any(), any()))
                .thenReturn(Route.builder().pathPoints(List.of()).build());
        GpsSimulationService simulation = new GpsSimulationService(routes, tracking);

        simulation.startSimulation(new SimulateRouteRequest(
                "1", null, null,
                new CoordinateDto(36.85, 10.32), new CoordinateDto(36.84, 10.32),
                null, null, TargetType.HOSPITAL));
        simulation.shutdown();

        verify(tracking).startSimulatedTracking(
                eq("1"), isNull(), isNull(), eq(TargetType.HOSPITAL), any(), any());
    }
}
