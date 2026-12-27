package com.promethea.atlas.waypoint.common;

public abstract class ConflictException extends ErrorDeNegocio {
    protected ConflictException(String message) {
        super(message);
    }

    protected ConflictException(String message, Object referencia) {
        super(message, referencia);
    }
}
