package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.jspecify.annotations.Nullable;

/**
 * Un punto de la polilínea.
 *
 * @param ts la hora del dispositivo, que es la que ordena el recorrido
 * @param stopped velocidad menor a 1 km/h, para marcar las paradas sobre el mapa
 */
public record TrackPoint(
        OffsetDateTime ts,
        BigDecimal lat,
        BigDecimal lon,
        @Nullable BigDecimal speedKmh,
        boolean stopped) {

    /*
    ESQUELETO · TrackPoint
    Ya está    Los componentes.
    Orden      1 desde.
    Terminaste Compila con el método escrito. Al terminar, borra este comentario.

    1 · desde
    Firma     public static TrackPoint desde(Position posicion)
    Hace      Copia ts, lat, lon y speedKmh; stopped es posicion.detenido().
    */
}
