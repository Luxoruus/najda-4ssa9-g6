package com.najda.hospital_service.util;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Tests unitaires de la formule de Haversine (aucune base de données, aucun contexte Spring).
 */
class DistanceCalculatorTest {

    // Point de référence "Tunis centre" utilisé dans les tests de l'endpoint nearest
    private static final double TUNIS_LAT = 36.80;
    private static final double TUNIS_LNG = 10.18;

    // Coordonnées du CHU Charles Nicolle (données de départ)
    private static final double CHARLES_NICOLLE_LAT = 36.7986;
    private static final double CHARLES_NICOLLE_LNG = 10.1583;

    @Test
    @DisplayName("La distance d'un point à lui-même est nulle")
    void distanceNullePourUnMemePoint() {
        double distance = DistanceCalculator.haversineKm(TUNIS_LAT, TUNIS_LNG, TUNIS_LAT, TUNIS_LNG);

        assertThat(distance).isEqualTo(0.0);
    }

    @Test
    @DisplayName("Tunis centre -> CHU Charles Nicolle : environ 1,9 km")
    void valeurConnueTunisCharlesNicolle() {
        double distance = DistanceCalculator.haversineKm(
                TUNIS_LAT, TUNIS_LNG, CHARLES_NICOLLE_LAT, CHARLES_NICOLLE_LNG);

        // Tolérance de 100 m
        assertThat(distance).isCloseTo(1.94, within(0.1));
    }

    @Test
    @DisplayName("La distance A -> B est égale à la distance B -> A")
    void symetrie() {
        double aller = DistanceCalculator.haversineKm(
                TUNIS_LAT, TUNIS_LNG, CHARLES_NICOLLE_LAT, CHARLES_NICOLLE_LNG);
        double retour = DistanceCalculator.haversineKm(
                CHARLES_NICOLLE_LAT, CHARLES_NICOLLE_LNG, TUNIS_LAT, TUNIS_LNG);

        assertThat(aller).isCloseTo(retour, within(1e-9));
    }
}
