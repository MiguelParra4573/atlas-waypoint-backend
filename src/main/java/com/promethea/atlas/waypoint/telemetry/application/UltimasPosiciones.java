package com.promethea.atlas.waypoint.telemetry.application;

import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UltimasPosiciones {

    Flux<UltimaPosicion> todas();

    Mono<Void> guardarTodas(List<UltimaPosicion> posiciones);

    Mono<Boolean> guardarSiEsMasNueva(UltimaPosicion posicion);
}
