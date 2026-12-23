package com.promethea.atlas.waypoint.telemetry.application;

import reactor.core.publisher.Mono;

/** Puerto: busca el dispositivo GPS cuyo IMEI es el identificador que manda el cliente. */
public interface DispositivosDeIngesta {

    /** Vacío si no hay ningún dispositivo con ese IMEI, activo o no. */
    Mono<DispositivoDeIngesta> buscarPorImei(String imei);
}
