package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.application.EstadoDeConexion;
import org.jspecify.annotations.Nullable;

/** El estado de la conexión de un GPS, para probarla mientras se instala. */
public record ConexionResponse(
        @Nullable UltimaSenalResponse lastSignal,
        @Nullable UltimoRechazoResponse lastRejection,
        @Nullable UltimaLecturaResponse lastReading) {

    static ConexionResponse desde(EstadoDeConexion estado) {
        return new ConexionResponse(
                UltimaSenalResponse.desde(estado.senal()),
                UltimoRechazoResponse.desde(estado.rechazo()),
                UltimaLecturaResponse.desde(estado.senal()));
    }
}
