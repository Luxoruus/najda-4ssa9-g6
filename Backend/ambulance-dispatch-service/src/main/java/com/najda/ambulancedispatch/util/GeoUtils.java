package com.najda.ambulancedispatch.util;

import org.locationtech.jts.geom.Coordinate;
import org.locationtech.jts.geom.GeometryFactory;
import org.locationtech.jts.geom.Point;
import org.locationtech.jts.geom.PrecisionModel;

/**
 * PostGIS Point (SRID 4326: longitude = X, latitude = Y) and Haversine utilities.
 */
public final class GeoUtils {

    private static final GeometryFactory GEOMETRY_FACTORY = new GeometryFactory(new PrecisionModel(), 4326);
    private static final double EARTH_RADIUS_KM = 6371.0;
    private static final double URBAN_EMERGENCY_SPEED_KMH = 50.0;

    private GeoUtils() {
    }

    /**
     * PostGIS & JTS expect (longitude, latitude) for (X, Y).
     */
    public static Point toPoint(double latitude, double longitude) {
        Point point = GEOMETRY_FACTORY.createPoint(new Coordinate(longitude, latitude));
        point.setSRID(4326);
        return point;
    }

    public static Double getLatitude(Point point) {
        return point != null ? point.getY() : null;
    }

    public static Double getLongitude(Point point) {
        return point != null ? point.getX() : null;
    }

    public static double distanceKm(double lat1, double lon1, double lat2, double lon2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return Math.round((EARTH_RADIUS_KM * c) * 100.0) / 100.0;
    }

    public static int estimateEtaMinutes(double distanceKm) {
        if (distanceKm < 0.05) {
            return 0;
        }
        return Math.max(1, (int) Math.ceil((distanceKm / URBAN_EMERGENCY_SPEED_KMH) * 60.0));
    }
}
