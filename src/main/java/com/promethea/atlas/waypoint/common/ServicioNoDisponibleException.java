package com.promethea.atlas.waypoint.common;

/** Una función que hay que configurar no lo está todavía: el handler responde 503. */
public abstract class ServicioNoDisponibleException extends ErrorDeNegocio {

    protected ServicioNoDisponibleException(String message) {
        super(message);
    }

    protected ServicioNoDisponibleException(String message, Object referencia) {
        super(message, referencia);
    }
}
