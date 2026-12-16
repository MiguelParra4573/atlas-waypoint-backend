package com.promethea.atlas.waypoint.telemetry.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · StreamDeFlotaTests
Qué es     Prueba unitaria del caso de uso con un sink real en memoria, sin Spring.
Corre con  `./mvnw test -Dtest=StreamDeFlotaTests`
Terminaste Las tres pruebas pasan. Al terminar, borra este comentario.
Igual a    SinkDeFlotaEnMemoriaTests, para StepVerifier con un Flux que no termina.
*/
class StreamDeFlotaTests {

    /*
    0 · Preparación común
    Campos    Un SinkDeFlotaEnMemoria con new y el StreamDeFlota con él.
    */

    /*
    1 · sinLastEventIdEntregaLoQueLlegaDesdeAhora   (etapa 3)
    Ejecuta   Publicar un evento, abrir con null y publicar otro.
    Comprueba Llega solo el segundo.
    */
    @Test
    void sinLastEventIdEntregaLoQueLlegaDesdeAhora() {}

    /*
    2 · conLastEventIdNoRepiteLoYaVisto   (criterio 6)
    Ejecuta   Publicar siete eventos (ids del 1 al 7) y después abrir(5L).
    Comprueba Llegan el 6 y el 7, reenviados desde la ventana del sink, y ninguno ya visto.
    */
    @Test
    void conLastEventIdNoRepiteLoYaVisto() {}

    /*
    3 · unClienteLentoRecibeElUltimo   (criterio 3)
    Prepara   StepVerifier.create(stream.degradar(sink.suscribir()), 0): sin pedir nada.
    Ejecuta   Publicar cinco eventos y después pedir uno con .thenRequest(1).
    Comprueba Recibe el quinto, no el primero.
    */
    @Test
    void unClienteLentoRecibeElUltimo() {}
}
