package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.PuntoDeEntrega;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Puerto de salida: lo que las reglas necesitan de las entregas y de sus puntos. */
public interface EntregasVigiladas {

    /** La entrega en curso del vehículo ({@code IN_TRANSIT} o {@code DELAYED}); vacío si no. */
    Mono<EntregaVigilada> activaDe(UUID vehicleId);

    /** Los puntos de entrega activos, cada uno con su radio. */
    Flux<PuntoDeEntrega> puntosActivos();
}
