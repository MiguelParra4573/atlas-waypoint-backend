package com.promethea.atlas.waypoint.fleet.application;

/** El polígono ya leído de una geocerca activa, para quien quiera recordarlo unos segundos. */
public interface Perimetro {

    /** El nombre de la geocerca. */
    String nombre();

    boolean contiene(double lat, double lon);
}
