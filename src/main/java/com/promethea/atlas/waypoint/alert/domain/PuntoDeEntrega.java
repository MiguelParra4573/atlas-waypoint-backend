package com.promethea.atlas.waypoint.alert.domain;

/**
 * Un punto de entrega con su radio, tal como lo necesita {@code LONG_STOP}: una parada dentro del
 * radio es legítima.
 */
public record PuntoDeEntrega(PuntoGeo centro, int radioM) {

    /*
    ESQUELETO · PuntoDeEntrega
    Qué es     Record de dominio. Ya están los componentes.
    Orden      1 cubre.
    Terminaste PuntoDeEntregaTests pasa entera. Al terminar, borra este comentario.

    1 · cubre
    Firma     public boolean cubre(PuntoGeo punto)
    Devuelve  true si punto está a radioM metros o menos del centro.
    La idea   Fórmula de haversine: la distancia sobre la superficie de la Tierra.
    Hace      1. double latA, latB: las latitudes del centro y del punto en radianes, con
                 Math.toRadians.
              2. double dLat y dLon: las diferencias de latitud y de longitud, en radianes.
              3. double h: Math.pow(Math.sin(dLat / 2), 2) + Math.cos(latA) * Math.cos(latB)
                 * Math.pow(Math.sin(dLon / 2), 2).
              4. double metros: 2 * 6_371_000 * Math.asin(Math.sqrt(h)).
              5. Devuelve metros <= radioM.
    Igual a   Recorrido.distanciaMetros, en backend/simulator.
    */
}
