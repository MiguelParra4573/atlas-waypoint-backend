package com.promethea.atlas.waypoint.telemetry.application;

/*
ESQUELETO · ConsultaDePosiciones
Qué es     Puerto de salida: lee el histórico de posiciones (etapas 2 y 4 de P12).
Lo usan    DetalleDeVehiculoService. Lo implementa ConsultaDePosicionesAdapter.
Ojo        No es HistorialDePosiciones, el puerto de escritura de P09: ese guarda y este lee. Si
           los juntas, la prueba de la ingesta tendría que simular consultas que no usa.
Terminaste Compila con las dos firmas escritas. Al terminar, borra este comentario.

1 · ultima
Firma     Mono<Position> ultima(UUID vehicleId)
Devuelve  La posición con el ts más reciente, o vacío si el vehículo nunca mandó telemetría.

2 · recorrido
Firma     Flux<Position> recorrido(UUID vehicleId, RangoDeRecorrido rango, int limite)
Devuelve  Las posiciones del rango ordenadas por ts, como mucho limite. Vacío si no hay.
*/
public interface ConsultaDePosiciones {}
