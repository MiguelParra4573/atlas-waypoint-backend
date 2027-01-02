package com.promethea.atlas.waypoint.delivery.domain;

import java.time.OffsetDateTime;

/**
 * Las horas con que se planificó una jornada. Se copian del horario laboral al crearla: cambiar el
 * horario después no la altera.
 *
 * @param departureAt cuándo sale del centro, ya cargado
 * @param returnLimitAt hasta cuándo puede volver
 * @param serviceMinutes minutos de atención en cada parada
 * @param breakMinutes pausa dentro de la ruta; cero si no hay
 */
public record PlannedHours(
        OffsetDateTime departureAt,
        OffsetDateTime returnLimitAt,
        int serviceMinutes,
        int breakMinutes) {

    public PlannedHours {
        if (!returnLimitAt.isAfter(departureAt)) {
            throw new IllegalArgumentException("El regreso debe ser posterior a la salida");
        }
        if (serviceMinutes < 0 || breakMinutes < 0) {
            throw new IllegalArgumentException("Los minutos no pueden ser negativos");
        }
    }
}
