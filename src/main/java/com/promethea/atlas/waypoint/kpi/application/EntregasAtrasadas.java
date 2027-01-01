package com.promethea.atlas.waypoint.kpi.application;

import reactor.core.publisher.Mono;

/** Puerto de salida: cuántas entregas están atrasadas ahora. Es una foto, no depende del rango. */
public interface EntregasAtrasadas {

    Mono<Long> contar();
}
