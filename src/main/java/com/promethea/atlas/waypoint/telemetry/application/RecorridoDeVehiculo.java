package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.CorteDeSenal;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * El recorrido de un vehículo en un rango, ordenado por la hora del dispositivo. Vacío si no hubo
 * telemetría en ese rango: no es un error (criterio 5 de P12).
 *
 * @param puntosOriginales cuántos puntos había en el rango antes de reducir
 * @param reducido si {@code puntos} es una versión simplificada (G-WPT-041)
 * @param distanciaKm kilómetros de todas las lecturas del rango, sin contar los cortes, con un
 *     decimal
 * @param cortes cortes de señal del rango, de todas las lecturas
 */
public record RecorridoDeVehiculo(
        OffsetDateTime desde,
        OffsetDateTime hasta,
        List<Position> puntos,
        int puntosOriginales,
        boolean reducido,
        double distanciaKm,
        List<CorteDeSenal> cortes) {}
