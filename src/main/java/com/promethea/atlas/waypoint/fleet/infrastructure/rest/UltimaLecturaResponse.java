package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.application.SenalDeDispositivo;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Los datos de la última lectura aceptada.
 *
 * @param deviceTime la hora que puso el equipo, no la del servidor
 */
public record UltimaLecturaResponse(
        Instant deviceTime, double lat, double lon, double speedKmh, @Nullable Double accuracyM) {

    static @Nullable UltimaLecturaResponse desde(@Nullable SenalDeDispositivo senal) {
        if (senal == null) {
            return null;
        }
        var lectura = senal.lectura();
        return new UltimaLecturaResponse(
                lectura.horaDelEquipo(),
                lectura.lat(),
                lectura.lon(),
                lectura.speedKmh(),
                lectura.precisionM());
    }
}
