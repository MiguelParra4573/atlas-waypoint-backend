package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.application.MotivoDeRechazo;
import com.promethea.atlas.waypoint.fleet.application.RechazoDeDispositivo;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** El último envío no aceptado: cuándo llegó y por qué se rechazó. */
public record UltimoRechazoResponse(Instant at, MotivoDeRechazo reason) {

    static @Nullable UltimoRechazoResponse desde(@Nullable RechazoDeDispositivo rechazo) {
        return rechazo == null ? null : new UltimoRechazoResponse(rechazo.en(), rechazo.motivo());
    }
}
