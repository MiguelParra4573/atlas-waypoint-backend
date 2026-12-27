package com.promethea.atlas.waypoint.common;

import java.util.Optional;

public abstract class UnauthorizedException extends ErrorDeNegocio {

    protected UnauthorizedException(String message) {
        super(message);
    }

    protected UnauthorizedException(String message, Object referencia) {
        super(message, referencia);
    }

    /** Código estable para que el cliente distinga el caso sin leer el texto. */
    public Optional<String> codigo() {
        return Optional.empty();
    }
}
