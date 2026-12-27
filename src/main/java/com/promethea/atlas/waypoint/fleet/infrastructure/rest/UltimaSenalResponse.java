package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.application.FuenteDeSenal;
import com.promethea.atlas.waypoint.fleet.application.SenalDeDispositivo;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** La última lectura aceptada: cuándo la recibió el servidor y por dónde llegó. */
public record UltimaSenalResponse(Instant receivedAt, FuenteDeSenal source) {

    static @Nullable UltimaSenalResponse desde(@Nullable SenalDeDispositivo senal) {
        return senal == null ? null : new UltimaSenalResponse(senal.recibida(), senal.fuente());
    }
}
