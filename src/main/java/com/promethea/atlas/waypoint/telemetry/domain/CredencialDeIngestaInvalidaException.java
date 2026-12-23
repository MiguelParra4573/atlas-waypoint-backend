package com.promethea.atlas.waypoint.telemetry.domain;

import com.promethea.atlas.waypoint.common.UnauthorizedException;

/** Falta el token del dispositivo, o el secreto del servidor Traccar, o no coincide: 401. */
public class CredencialDeIngestaInvalidaException extends UnauthorizedException {

    private static final long serialVersionUID = 1L;

    public CredencialDeIngestaInvalidaException(String message) {
        super(message);
    }
}
