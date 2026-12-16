package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.Position;
import reactor.core.publisher.Mono;

public interface HistorialDePosiciones {

    Mono<Boolean> guardar(Position posicion);
}
