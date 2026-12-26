package com.promethea.atlas.waypoint.telemetry.domain;

import com.promethea.atlas.waypoint.common.ServicioNoDisponibleException;

/** El endpoint de Traccar está apagado porque no hay secreto configurado: 503. */
public class IngestaHttpNoConfiguradaException extends ServicioNoDisponibleException {

    private static final long serialVersionUID = 1L;

    public IngestaHttpNoConfiguradaException(String message) {
        super(message);
    }
}
