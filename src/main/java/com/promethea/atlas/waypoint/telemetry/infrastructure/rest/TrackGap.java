package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.domain.CorteDeSenal;
import java.time.OffsetDateTime;

/**
 * Un corte de señal del recorrido.
 *
 * @param from la hora de la última lectura antes del corte
 * @param to la hora de la primera lectura después
 */
public record TrackGap(OffsetDateTime from, OffsetDateTime to) {

    public static TrackGap desde(CorteDeSenal corte) {
        return new TrackGap(corte.desde(), corte.hasta());
    }
}
