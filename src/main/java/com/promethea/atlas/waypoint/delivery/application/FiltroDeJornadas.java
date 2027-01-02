package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.FiltroInvalidoException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import java.time.LocalDate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Qué jornadas listar: de {@code desde} a {@code hasta}, los dos días incluidos. */
public record FiltroDeJornadas(
        LocalDate desde,
        LocalDate hasta,
        @Nullable UUID vehicleId,
        @Nullable WorkdayStatus status) {

    public static final int DIAS_MAXIMOS = 31;

    public FiltroDeJornadas {
        if (hasta.isBefore(desde)) {
            throw new FiltroInvalidoException(
                    "to", "La fecha inicial no puede ser posterior a la final.");
        }
        if (hasta.isAfter(desde.plusDays(DIAS_MAXIMOS - 1L))) {
            throw new FiltroInvalidoException(
                    "to", "Elige un rango más corto: el máximo es de " + DIAS_MAXIMOS + " días.");
        }
    }
}
