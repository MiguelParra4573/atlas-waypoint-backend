package com.promethea.atlas.waypoint.telemetry.application;

import java.util.List;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface UltimasPosiciones {

    Flux<UltimaPosicion> todas();

    Mono<Void> guardarTodas(List<UltimaPosicion> posiciones);

    /*
    ESQUELETO · guardarSiEsMasNueva   (P11, G-WPT-019)
    Firma     Mono<Boolean> guardarSiEsMasNueva(UltimaPosicion posicion);
    Devuelve  true si la guardó, porque su ts es más nuevo que el guardado o no había ninguna;
              false si la guardada es igual o más nueva, y entonces no la toca.
    Por qué   El simulador manda posiciones desordenadas a propósito. Sin comparar, una vieja
              pisaría a la nueva y el vehículo saltaría hacia atrás en el mapa.
    Terminaste Al escribir la firma, borra este comentario.
    */
}
