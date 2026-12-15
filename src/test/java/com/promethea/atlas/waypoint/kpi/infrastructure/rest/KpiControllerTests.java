package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · KpiControllerTests
Qué es     Prueba del endpoint GET /kpis con la aplicación completa y WebTestClient.
Corre con  `./mvnw test -Dtest=KpiControllerTests` (necesita Podman encendido)
Terminaste Las cuatro pruebas pasan. Al terminar, borra este comentario.
Igual a    DeliveryControllerTests, en delivery.
*/
class KpiControllerTests {

    /*
    1 · sinSesionDa401   (camino C1)
    Ejecuta   GET /kpis?desde=...&hasta=... sin token.
    Comprueba 401.
    */
    @Test
    void sinSesionDa401() {}

    /*
    2 · devuelveLosCuatroKpis   (criterio 1)
    Prepara   Datos conocidos en delivery, position y vehicle, y un token de SUPERVISOR.
    Ejecuta   GET /kpis con un rango que los cubre.
    Comprueba 200 y los cuatro valores iguales al cálculo hecho a mano.
    */
    @Test
    void devuelveLosCuatroKpis() {}

    /*
    3 · dosPeticionesSeguidasDanLoMismo   (criterio 2)
    Ejecuta   Dos GET /kpis seguidos con el mismo rango.
    Comprueba Mismo cuerpo, con la misma hora de cálculo: la segunda salió de la caché.
    */
    @Test
    void dosPeticionesSeguidasDanLoMismo() {}

    /*
    4 · rangoAlRevesDa422
    Ejecuta   GET /kpis con hasta anterior a desde.
    Comprueba 422 y no 500.
    */
    @Test
    void rangoAlRevesDa422() {}
}
