package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.PuntoDeEntrega;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Puerto de salida: lo que las reglas necesitan de las entregas y de sus puntos. */
public interface EntregasVigiladas {

    /**
     * La entrega suelta en curso del vehículo ({@code IN_TRANSIT} o {@code DELAYED}); vacío si no.
     * Los paquetes no: su resultado se anota horas después y darían retrasos falsos.
     */
    Mono<EntregaVigilada> activaDe(UUID vehicleId);

    /**
     * Los puntos de entrega activos que pueden cubrir esa posición, cada uno con su radio. La
     * ubicación de un paquete solo cuenta para el vehículo que la visita ese día: si no, cada
     * cliente atendido dejaría una zona sin vigilar para toda la flota.
     */
    Flux<PuntoDeEntrega> puntosCercanos(PosicionEvaluada posicion);
}
