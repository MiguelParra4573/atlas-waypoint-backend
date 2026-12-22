package com.promethea.atlas.waypoint.alert.domain;

/**
 * Un punto de entrega con su radio, tal como lo necesita {@code LONG_STOP}: una parada dentro del
 * radio es legítima.
 */
public record PuntoDeEntrega(PuntoGeo centro, int radioM) {

    private static final double RADIO_DE_LA_TIERRA_M = 6_371_000;

    /** true si el punto está a {@code radioM} metros o menos del centro (haversine). */
    public boolean cubre(PuntoGeo punto) {
        double latA = Math.toRadians(centro.lat());
        double latB = Math.toRadians(punto.lat());
        double dLat = latB - latA;
        double dLon = Math.toRadians(punto.lon() - centro.lon());
        double h =
                Math.pow(Math.sin(dLat / 2), 2)
                        + Math.cos(latA) * Math.cos(latB) * Math.pow(Math.sin(dLon / 2), 2);
        double metros = 2 * RADIO_DE_LA_TIERRA_M * Math.asin(Math.sqrt(h));
        return metros <= radioM;
    }
}
