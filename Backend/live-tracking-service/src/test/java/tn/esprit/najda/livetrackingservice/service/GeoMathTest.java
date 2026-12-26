package tn.esprit.najda.livetrackingservice.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GeoMathTest {

    @Test
    void haversineMeters_samePointReturnsZero() {
        double distance = GeoMath.haversineMeters(36.8529, 10.3233, 36.8529, 10.3233);
        assertEquals(0.0, distance, 0.001);
    }

    @Test
    void haversineMeters_carthageToLeKramIsAroundOneKilometer() {
        double distance = GeoMath.haversineMeters(36.8529, 10.3233, 36.8442, 10.3208);
        assertTrue(distance > 900 && distance < 1100,
                "Expected ~990m between Carthage and Le Kram, got " + distance);
    }

    @Test
    void bearingDegrees_dueNorthIsNearZeroAndDueEastIsNearNinety() {
        double north = GeoMath.bearingDegrees(36.8000, 10.2000, 36.9000, 10.2000);
        double east = GeoMath.bearingDegrees(36.8000, 10.2000, 36.8000, 10.3000);

        assertEquals(0.0, north, 0.5);
        assertEquals(90.0, east, 0.5);
    }
}