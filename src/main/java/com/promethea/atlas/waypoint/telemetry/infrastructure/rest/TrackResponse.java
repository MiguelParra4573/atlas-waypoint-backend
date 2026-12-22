package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.RecorridoDeVehiculo;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Respuesta de {@code GET /vehicles/{id}/track}: el rango efectivo y los puntos de la polilínea,
 * ordenados por la hora del dispositivo. {@code points} vacío no es un error.
 */
public record TrackResponse(OffsetDateTime from, OffsetDateTime to, List<TrackPoint> points) {

    public static TrackResponse desde(RecorridoDeVehiculo recorrido) {
        return new TrackResponse(
                recorrido.desde(),
                recorrido.hasta(),
                recorrido.puntos().stream().map(TrackPoint::desde).toList());
    }
}
