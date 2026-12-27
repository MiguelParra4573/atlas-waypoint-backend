package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.UnauthorizedException;

public class InvalidSessionException extends UnauthorizedException {

    public InvalidSessionException() {
        super("Tu sesión no es válida o venció. Inicia sesión de nuevo.");
    }
}
