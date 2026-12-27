package com.promethea.atlas.waypoint.telemetry.application;

import java.util.List;

/**
 * Qué alertas del historial se piden según su estado. Los estados son el texto de la columna:
 * telemetry no importa clases de alert.
 */
public enum EstadosDeAlerta {
    /** Sin filtro; no es un valor que se pueda pedir. */
    TODAS,
    /** Las que siguen abiertas, reconocidas o no. */
    OPEN,
    ACTIVE,
    ACKNOWLEDGED,
    RESOLVED;

    /** Los textos de la columna {@code status} que entran. */
    public List<String> estados() {
        return switch (this) {
            case TODAS -> List.of("ACTIVE", "ACKNOWLEDGED", "RESOLVED");
            case OPEN -> List.of("ACTIVE", "ACKNOWLEDGED");
            case ACTIVE, ACKNOWLEDGED, RESOLVED -> List.of(name());
        };
    }
}
