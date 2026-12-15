package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · SinkDeFlotaEnMemoriaTests
Qué es     Prueba unitaria del sink, sin Spring: el sink con new.
Corre con  `./mvnw test -Dtest=SinkDeFlotaEnMemoriaTests`
Terminaste Las cuatro pruebas pasan. Al terminar, borra este comentario.
Concepto   StepVerifier con un Flux que no termina. Se publica dentro de .then(() -> ...), se
           comprueba con expectNext o assertNext, y se cierra con .thenCancel().verify(): sin
           thenCancel, la prueba esperaría para siempre un final que no llega.
*/
class SinkDeFlotaEnMemoriaTests {

    /*
    1 · cadaEventoLlevaUnIdCreciente   (criterio 6)
    Ejecuta   Suscribirse y publicar tres eventos con EventoDeFlota.nuevo.
    Comprueba Llegan con id 1, 2 y 3, en orden.
    */
    @Test
    void cadaEventoLlevaUnIdCreciente() {}

    /*
    2 · dosSuscriptoresRecibenLoMismo   (criterio 5)
    Prepara   Dos suscripciones, cada una guardando en su propia lista.
    Ejecuta   Publicar dos eventos.
    Comprueba Las dos listas son iguales.
    */
    @Test
    void dosSuscriptoresRecibenLoMismo() {}

    /*
    3 · unSuscriptorLentoNoFrenaAlPublicador   (criterio 3)
    Prepara   Un suscriptor que no pide nada: StepVerifier.create(sink.suscribir(), 0), que
              arranca con demanda cero.
    Ejecuta   Publicar mil eventos y medir con System.nanoTime().
    Comprueba publicar vuelve en milisegundos, sin bloquear, y otro suscriptor normal recibe los
              mil.
    */
    @Test
    void unSuscriptorLentoNoFrenaAlPublicador() {}

    /*
    4 · sinSuscriptoresNoFalla
    Comprueba publicar sin nadie escuchando no lanza nada, y el siguiente id sigue creciendo.
    */
    @Test
    void sinSuscriptoresNoFalla() {}
}
