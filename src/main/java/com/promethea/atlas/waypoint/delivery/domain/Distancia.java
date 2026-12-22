package com.promethea.atlas.waypoint.delivery.domain;

/**
 * Distancia entre dos puntos de la Tierra; la usan la salida del origen y la llegada al destino.
 */
public final class Distancia {

    private static final double RADIO_TIERRA_M = 6_371_000;

    private Distancia() {}

    /** Distancia en metros sobre la superficie de la Tierra, por la fórmula de haversine. */
    public static double metros(double latA, double lonA, double latB, double lonB) {
        double dLat = Math.toRadians(latB - latA);
        double dLon = Math.toRadians(lonB - lonA);
        double h =
                Math.pow(Math.sin(dLat / 2), 2)
                        + Math.cos(Math.toRadians(latA))
                                * Math.cos(Math.toRadians(latB))
                                * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * RADIO_TIERRA_M * Math.asin(Math.sqrt(h));
    }
}
