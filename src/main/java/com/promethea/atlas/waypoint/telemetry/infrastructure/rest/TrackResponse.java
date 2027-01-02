package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.RecorridoDeVehiculo;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Respuesta de {@code GET /vehicles/{id}/track}: el rango efectivo y los puntos de la polilínea,
 * ordenados por la hora del dispositivo. {@code points} vacío no es un error.
 *
 * @param truncated {@code true} si {@code points} es una versión reducida del recorrido
 * @param originalPoints cuántos puntos tenía el rango antes de reducir
 * @param distanceKm kilómetros del rango, con un decimal, sin contar los cortes de señal
 * @param gaps cortes de señal: lecturas seguidas separadas por más de 2 minutos
 */
public record TrackResponse(
        OffsetDateTime from,
        OffsetDateTime to,
        List<TrackPoint> points,
        boolean truncated,
        int originalPoints,
        double distanceKm,
        List<TrackGap> gaps) {

    public static TrackResponse desde(RecorridoDeVehiculo recorrido) {
        return new TrackResponse(
                recorrido.desde(),
                recorrido.hasta(),
                recorrido.puntos().stream().map(TrackPoint::desde).toList(),
                recorrido.reducido(),
                recorrido.puntosOriginales(),
                recorrido.distanciaKm(),
                recorrido.cortes().stream().map(TrackGap::desde).toList());
    }
}
