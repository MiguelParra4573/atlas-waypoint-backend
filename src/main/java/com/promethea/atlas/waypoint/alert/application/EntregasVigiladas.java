package com.promethea.atlas.waypoint.alert.application;

/*
ESQUELETO · EntregasVigiladas
Qué es     Puerto de salida: lo que las reglas necesitan de las entregas y de los puntos de
           entrega.
Lo usan    DeliveryDelayedRule y LongStopRule. Lo implementa EntregasVigiladasAdapter.
Terminaste Compila con las firmas escritas. Al terminar, borra este comentario.

1 · activaDe
Firma     Mono<EntregaVigilada> activaDe(UUID vehicleId)
Devuelve  La entrega en curso del vehículo, IN_TRANSIT o DELAYED; vacío si no tiene.

2 · puntosActivos
Firma     Flux<PuntoDeEntrega> puntosActivos()
Devuelve  Los puntos de entrega con active = true, cada uno con su radio.
*/
public interface EntregasVigiladas {}
