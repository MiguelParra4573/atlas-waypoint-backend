package com.promethea.atlas.waypoint.common;

public abstract class UnauthorizedException extends ErrorDeNegocio {

    protected UnauthorizedException(String message) {
        super(message);
    }

    protected UnauthorizedException(String message, Object referencia) {
        super(message, referencia);
    }
}
