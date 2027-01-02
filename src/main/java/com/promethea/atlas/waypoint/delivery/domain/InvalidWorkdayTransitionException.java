package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Un cambio que el estado de la jornada no admite, como cancelar una que ya salió: 409. */
public class InvalidWorkdayTransitionException extends ConflictException {

    public InvalidWorkdayTransitionException(WorkdayStatus actual, WorkdayStatus destino) {
        super(
                actual == destino
                        ? "La ruta ya está " + NombresDeEstado.de(actual) + "."
                        : "La ruta está "
                                + NombresDeEstado.de(actual)
                                + ": no se puede "
                                + accion(destino)
                                + ".");
    }

    private static String accion(WorkdayStatus destino) {
        return switch (destino) {
            case DRAFT -> "reabrir";
            case CONFIRMED -> "confirmar";
            case IN_PROGRESS -> "iniciar";
            case CLOSED -> "cerrar";
            case CANCELLED -> "cancelar";
        };
    }
}
