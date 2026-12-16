package com.najda.hospital_service.util;

/**
 * Calcul de la distance entre deux points GPS avec la formule de Haversine.
 * Elle donne la distance "à vol d'oiseau" à la surface de la Terre (supposée sphérique).
 */
public final class DistanceCalculator {

    // Rayon moyen de la Terre en kilomètres
    private static final double EARTH_RADIUS_KM = 6371.0;

    // Classe utilitaire : pas d'instance
    private DistanceCalculator() {
    }

    /**
     * Distance en kilomètres entre (lat1, lng1) et (lat2, lng2), coordonnées en degrés.
     */
    public static double haversineKm(double lat1, double lng1, double lat2, double lng2) {
        // Les fonctions trigonométriques de Java travaillent en radians
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double rLat1 = Math.toRadians(lat1);
        double rLat2 = Math.toRadians(lat2);

        // a = sin²(Δlat/2) + cos(lat1) * cos(lat2) * sin²(Δlng/2)
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(rLat1) * Math.cos(rLat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);

        // c = angle au centre de la Terre entre les deux points (en radians)
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));

        // distance = rayon * angle
        return EARTH_RADIUS_KM * c;
    }
}
