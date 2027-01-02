package com.promethea.atlas.waypoint.delivery.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;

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

    /** Las del horario en una fecha, que tiene que ser laborable. */
    public static PlannedHours de(WorkSchedule horario, LocalDate fecha) {
        WorkdayHours dia = horario.para(fecha);
        Integer pausa = horario.breakMinutes();
        return new PlannedHours(
                Objects.requireNonNull(dia.departureAt(), "Día no laborable"),
                Objects.requireNonNull(dia.returnLimitAt(), "Día no laborable"),
                horario.serviceMinutes(),
                pausa == null ? 0 : pausa);
    }

    /**
     * Minutos que ese regreso se pasa de la hora límite; cero si cabe. Un minuto empezado cuenta
     * entero, para que pasarse por segundos no parezca que cabe.
     */
    public int minutosDeExceso(OffsetDateTime regreso) {
        long segundos = Duration.between(returnLimitAt, regreso).toSeconds();
        return segundos <= 0 ? 0 : Math.toIntExact((segundos + 59) / 60);
    }
}
