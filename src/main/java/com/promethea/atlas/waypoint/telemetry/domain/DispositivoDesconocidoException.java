package com.promethea.atlas.waypoint.telemetry.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;

/** El identificador no es el IMEI de un dispositivo GPS activo: 404. */
public class DispositivoDesconocidoException extends NotFoundException {

    private static final long serialVersionUID = 1L;

    public DispositivoDesconocidoException(String imei) {
        super("No hay un dispositivo activo con el identificador " + imei);
    }
}
