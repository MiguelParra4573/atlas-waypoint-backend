package com.promethea.atlas.waypoint.common;

public abstract class NotFoundException extends ErrorDeNegocio {

    protected NotFoundException(String message) {
        super(message);
    }

    protected NotFoundException(String message, Object referencia) {
        super(message, referencia);
    }
}
