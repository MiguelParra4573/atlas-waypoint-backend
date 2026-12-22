package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.domain.Position;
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

    public static TrackPoint desde(Position posicion) {
        return new TrackPoint(
                posicion.ts(),
                posicion.lat(),
                posicion.lon(),
                posicion.speedKmh(),
                posicion.detenido());
    }
}
