package com.promethea.atlas.waypoint.telemetry.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · DetalleDeVehiculoServiceTests
Qué es     Prueba unitaria del caso de uso, con los tres puertos simulados y la hora fija.
Corre con  `./mvnw test -Dtest=DetalleDeVehiculoServiceTests`
Terminaste Las seis pruebas pasan. Al terminar, borra este comentario.
Igual a    AuthServiceTests.java, en security: mocks, Clock.fixed y StepVerifier.
*/
class DetalleDeVehiculoServiceTests {

    /*
    0 · Preparación común
    Campos    Los tres puertos con mock(...), unas DetalleProperties con 2 horas y los topes nulos,
              Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC) y el servicio con new.
    @BeforeEach  fichas.buscar(id) devuelve una ficha sin entrega ni conductor.
    */

    /*
    1 · detalleConLaUltimaPosicion   (etapas 1 y 2)
    Prepara   posiciones.ultima(id) devuelve una Position.
    Comprueba El detalle trae la ficha y esa posición.
    */
    @Test
    void detalleConLaUltimaPosicion() {}

    /*
    2 · vehiculoSinTelemetriaTraeLaPosicionVacia   (criterio 5)
    Prepara   posiciones.ultima(id) devuelve Mono.empty().
    Comprueba El detalle llega igual, con ultimaPosicion null: no falla ni queda vacío.
    */
    @Test
    void vehiculoSinTelemetriaTraeLaPosicionVacia() {}

    /*
    3 · vehiculoInexistenteDa404   (camino de error 3)
    Prepara   fichas.buscar(id) devuelve Mono.empty().
    Comprueba expectError(VehiculoInexistenteException.class) en detalle, en recorrido y en alertas.
    */
    @Test
    void vehiculoInexistenteDa404() {}

    /*
    4 · sinRangoPideLasUltimasDosHoras   (criterio 4)
    Prepara   posiciones.recorrido(any(), any(), anyInt()) devuelve Flux.empty().
    Ejecuta   recorrido(id, null, null).
    Comprueba Con un ArgumentCaptor, el rango pedido va de 08:00 a 10:00, y el límite es
              Integer.MAX_VALUE porque limiteDePuntos es nulo.
    */
    @Test
    void sinRangoPideLasUltimasDosHoras() {}

    /*
    5 · rangoInvertidoNoConsulta   (camino de error 2)
    Comprueba expectError(RangoInvalidoException.class) y verify(posiciones, never()).recorrido(...).
    */
    @Test
    void rangoInvertidoNoConsulta() {}

    /*
    6 · lasAlertasSonLasDelPuerto   (etapa 6)
    Prepara   alertas.delVehiculo(id) devuelve dos.
    Comprueba StepVerifier recibe las dos en el mismo orden.
    */
    @Test
    void lasAlertasSonLasDelPuerto() {}
}
