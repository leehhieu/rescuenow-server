package com.example.rescueserver.common.util;

/** Khoảng cách đường chim bay giữa hai toạ độ (công thức Haversine) — không cần Maps API. */
public final class GeoUtils {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private GeoUtils() {
    }

    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return 2 * EARTH_RADIUS_KM * Math.asin(Math.min(1.0, Math.sqrt(a)));
    }

    /** Làm tròn 1 chữ số thập phân để trả về API (Plan/02-api.md mục 1). */
    public static double roundKm(double km) {
        return Math.round(km * 10) / 10.0;
    }
}
