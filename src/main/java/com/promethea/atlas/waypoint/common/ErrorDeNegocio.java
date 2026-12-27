package com.promethea.atlas.waypoint.common;

import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Error cuyo mensaje lo lee una persona: no lleva identificadores, enums ni nombres internos. El
 * dato técnico va en {@link #referencia()}, que solo se escribe en el log del servidor.
 */
public abstract class ErrorDeNegocio extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final @Nullable String referencia;

    protected ErrorDeNegocio(String mensaje) {
        super(mensaje);
        this.referencia = null;
    }

    protected ErrorDeNegocio(String mensaje, Object referencia) {
        super(mensaje);
        this.referencia = Objects.toString(referencia);
    }

    public @Nullable String referencia() {
        return referencia;
    }
}
