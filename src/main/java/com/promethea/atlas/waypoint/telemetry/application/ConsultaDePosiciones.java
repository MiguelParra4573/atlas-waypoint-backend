package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.Position;
import com.promethea.atlas.waypoint.telemetry.domain.RangoDeRecorrido;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: lee el histórico de posiciones (etapas 2 y 4 de P12). Distinto de {@code
 * HistorialDePosiciones}, el puerto de escritura de la ingesta.
 */
public interface ConsultaDePosiciones {

    /** La posición con el ts más reciente, o vacío si el vehículo nunca mandó telemetría. */
    Mono<Position> ultima(UUID vehicleId);

    /** Las posiciones del rango ordenadas por ts, como mucho {@code limite}. */
    Flux<Position> recorrido(UUID vehicleId, RangoDeRecorrido rango, int limite);
}
