package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.ReconocimientoMultiple;
import java.util.List;
import java.util.UUID;

/** Respuesta de {@code POST /alerts/acknowledge}. */
public record ReconocimientoResponse(List<UUID> acknowledged, List<UUID> skipped) {

    public static ReconocimientoResponse desde(ReconocimientoMultiple resultado) {
        return new ReconocimientoResponse(resultado.reconocidas(), resultado.omitidas());
    }
}
