package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Un cambio que el estado de la jornada no admite, como cancelar una que ya salió: 409. */
public class InvalidWorkdayTransitionException extends ConflictException {

    public InvalidWorkdayTransitionException(WorkdayStatus actual, WorkdayStatus destino) {
        super(
                actual == destino
                        ? "La ruta ya está " + nombre(actual) + "."
                        : "La ruta está "
                                + nombre(actual)
                                + " y no puede pasar a "
                                + nombre(destino)
                                + ".");
    }

    private static String nombre(WorkdayStatus estado) {
        return switch (estado) {
            case DRAFT -> "en borrador";
            case CONFIRMED -> "confirmada";
            case IN_PROGRESS -> "en curso";
            case CLOSED -> "cerrada";
            case CANCELLED -> "cancelada";
        };
    }
}
