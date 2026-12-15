package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.UnauthorizedException;

public class InvalidSessionException extends UnauthorizedException {

    public InvalidSessionException() {
        super("La sesión no es válida: inicia sesión de nuevo");
    }
}
