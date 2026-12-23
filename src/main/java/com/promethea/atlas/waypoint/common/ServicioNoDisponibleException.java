package com.promethea.atlas.waypoint.common;

/** Una función que hay que configurar no lo está todavía: el handler responde 503. */
public abstract class ServicioNoDisponibleException extends RuntimeException {

    protected ServicioNoDisponibleException(String message) {
        super(message);
    }
}
