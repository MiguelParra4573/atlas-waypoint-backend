package com.promethea.atlas.waypoint.telemetry.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · IngestaDeTelemetriaTests
Qué es     Prueba unitaria del caso de uso, con los dos puertos simulados.
Corre con  `./mvnw test -Dtest=IngestaDeTelemetriaTests`
Terminaste Las cuatro pruebas pasan. Al terminar, borra este comentario.
Igual a    UserServiceTests, en security/application.
*/
class IngestaDeTelemetriaTests {

    /*
    0 · Preparación común
    Campos    mock(FlotaConocida.class), mock(HistorialDePosiciones.class) y el servicio con new.
              Una Position con Position.deTelemetria y valores fijos.
    @BeforeEach  flota.existe(any()) devuelve Mono.just(true).
    */

    /*
    1 · aceptaUnaLecturaNueva
    Prepara   historial.guardar(any()) devuelve Mono.just(true).
    Comprueba StepVerifier: expectNext(ACEPTADA) y verifyComplete().
    */
    @Test
    void aceptaUnaLecturaNueva() {}

    /*
    2 · unDuplicadoNoEsUnError   (camino de error 3)
    Prepara   historial.guardar devuelve Mono.just(false).
    Comprueba expectNext(DUPLICADA).
    */
    @Test
    void unDuplicadoNoEsUnError() {}

    /*
    3 · vehiculoDesconocidoNoSeGuarda   (camino de error 2)
    Prepara   flota.existe devuelve Mono.just(false).
    Comprueba expectError(VehiculoDesconocidoException.class) y verify(historial, never())
              .guardar(any()).
    */
    @Test
    void vehiculoDesconocidoNoSeGuarda() {}

    /*
    4 · siLaBaseFallaElErrorSale   (camino de error 5)
    Prepara   historial.guardar devuelve Mono.error(new IllegalStateException("sin conexión")).
    Comprueba expectError(IllegalStateException.class): es transitorio, y lo reintenta Kafka.
    */
    @Test
    void siLaBaseFallaElErrorSale() {}
}
