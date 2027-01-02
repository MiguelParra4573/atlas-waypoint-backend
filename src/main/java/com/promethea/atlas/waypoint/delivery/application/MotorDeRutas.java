package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Coordenada;
import com.promethea.atlas.waypoint.delivery.domain.Tramo;
import java.util.List;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: el motor que conoce las calles. Los dos métodos fallan con {@link
 * MotorDeRutasException}.
 */
public interface MotorDeRutas {

    /** Segundos de manejo de cada punto a cada otro: {@code [origen][destino]}, sin huecos. */
    Mono<double[][]> tiempos(List<Coordenada> puntos);

    /** Un tramo por cada par de puntos seguidos del recorrido, en su orden. */
    Mono<List<Tramo>> trazar(List<Coordenada> recorrido);
}
