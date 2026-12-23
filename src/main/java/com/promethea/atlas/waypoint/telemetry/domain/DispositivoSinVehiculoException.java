package com.promethea.atlas.waypoint.telemetry.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** El dispositivo existe pero no está asignado a ningún vehículo: 409. */
public class DispositivoSinVehiculoException extends ConflictException {

    private static final long serialVersionUID = 1L;

    public DispositivoSinVehiculoException(String imei) {
        super("El dispositivo " + imei + " no está asignado a ningún vehículo");
    }
}
