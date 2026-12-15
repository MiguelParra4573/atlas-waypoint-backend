package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import java.time.OffsetDateTime;
import java.util.List;

/**
 * Respuesta de {@code GET /vehicles/{id}/track}: el rango efectivo y los puntos de la polilínea,
 * ordenados por la hora del dispositivo. {@code points} vacío no es un error.
 */
public record TrackResponse(OffsetDateTime from, OffsetDateTime to, List<TrackPoint> points) {

    /*
    ESQUELETO · TrackResponse
    Ya está    Los componentes.
    Orden      1 desde.
    Terminaste VehicleDetailControllerTests.elRecorridoVieneOrdenadoPorHoraDelDispositivo pasa.
               Al terminar, borra este comentario.

    1 · desde
    Firma     public static TrackResponse desde(RecorridoDeVehiculo recorrido)
    Hace      El rango del recorrido y cada Position convertida con TrackPoint.desde, en el mismo
              orden.
    Pista     recorrido.puntos().stream().map(TrackPoint::desde).toList()
    */
}
