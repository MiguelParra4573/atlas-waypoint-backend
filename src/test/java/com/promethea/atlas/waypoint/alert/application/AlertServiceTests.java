package com.promethea.atlas.waypoint.alert.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · AlertServiceTests
Qué es     Prueba unitaria del caso de uso, con AlertStore simulado y la hora fija.
Corre con  `./mvnw test -Dtest=AlertServiceTests`
Terminaste Las cinco pruebas pasan. Al terminar, borra este comentario.
Igual a    AuthServiceTests, en security.
*/
class AlertServiceTests {

    /*
    0 · Preparación común
    Campos    AlertStore con mock(...), Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"),
              ZoneOffset.UTC) y el servicio con new. Una alerta de ejemplo con new Alert(...) y un
              id, en ACTIVE.
    */

    /*
    1 · reconocerDejaQuienYCuando   (etapa 2)
    Prepara   reconocerSiActiva devuelve true; buscar devuelve la alerta ya reconocida con
              alerta.reconocida(usuario, ahora).
    Comprueba ACKNOWLEDGED con ese usuario, y verify de reconocerSiActiva con la hora del reloj.
    */
    @Test
    void reconocerDejaQuienYCuando() {}

    /*
    2 · reconocerDosVecesDa409   (criterio 5, camino de error 2)
    Prepara   reconocerSiActiva devuelve false; buscar devuelve la alerta ACKNOWLEDGED por otro.
    Comprueba expectError(AlertNotActiveException.class).
    */
    @Test
    void reconocerDosVecesDa409() {}

    /*
    3 · reconocerUnaResueltaDa409   (camino de error 3)
    Prepara   reconocerSiActiva devuelve false; buscar devuelve una RESOLVED.
    Comprueba expectError(AlertNotActiveException.class).
    */
    @Test
    void reconocerUnaResueltaDa409() {}

    /*
    4 · alertaInexistenteDa404   (camino de error 4)
    Prepara   reconocerSiActiva devuelve false; buscar devuelve Mono.empty().
    Comprueba expectError(AlertNotFoundException.class).
    */
    @Test
    void alertaInexistenteDa404() {}

    /*
    5 · reconocerNoResuelve   (regla 3)
    Comprueba Con el mismo arreglo de la prueba 1: status().abierta() es true y resolvedAt es nulo.
    */
    @Test
    void reconocerNoResuelve() {}
}
