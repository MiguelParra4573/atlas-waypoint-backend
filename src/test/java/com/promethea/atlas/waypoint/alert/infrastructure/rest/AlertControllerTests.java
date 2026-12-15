package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · AlertControllerTests
Qué es     Prueba de integración por HTTP, con Postgres.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las seis pruebas pasan. Al terminar, borra este comentario.
Igual a    UserControllerTests, en security.
*/
class AlertControllerTests {

    /*
    0 · Preparación común
    Anota     Las tres anotaciones de UserControllerTests.
    Campos    @Autowired WebTestClient, TokensDePrueba, AlertRepository, VehicleRepository,
              AppUserRepository y DatabaseCleaner.
    @BeforeEach  limpiar; guardar un vehículo, una alerta SPEEDING ACTIVE y un usuario DESPACHADOR,
              que es a quien se atribuye el reconocimiento.
    Pista     Token de un usuario concreto: tokens.deUsuario(id, EnumSet.of(RECONOCER_ALERTAS)),
              y en la petición .headers(c -> c.setBearerAuth(token)).
    */

    /*
    1 · despachadorReconoce   (criterio 1, sin la parte del stream)
    Ejecuta   POST /alerts/{id}/acknowledge con el token del DESPACHADOR.
    Comprueba 200; $.status es ACKNOWLEDGED y $.acknowledgedBy es su id; en la base, igual.
    Sin decidir G-WPT-023: que el cambio llegue por SSE a los demás clientes se prueba con P11.
    */
    @Test
    void despachadorReconoce() {}

    /*
    2 · supervisorRecibe403   (criterio 2, camino de error 1)
    Ejecuta   El mismo POST con tokens.con(EnumSet.of(VER_OPERACION)), los permisos de SUPERVISOR.
    Comprueba 403, y la alerta sigue ACTIVE sin acknowledgedBy.
    */
    @Test
    void supervisorRecibe403() {}

    /*
    3 · reconocerDosVecesDa409   (criterio 5, camino de error 2)
    Comprueba El segundo POST, con otro usuario, da 409 y acknowledgedBy sigue siendo el primero.
    */
    @Test
    void reconocerDosVecesDa409() {}

    /*
    4 · alertaInexistenteDa404   (camino de error 4)
    */
    @Test
    void alertaInexistenteDa404() {}

    /*
    5 · panelDevuelveSoloAbiertas   (criterio 6)
    Prepara   Otra alerta, de otro tipo, ya resuelta.
    Comprueba GET /alerts da 200 con total 1; con ?size=500, $.size es 200.
    */
    @Test
    void panelDevuelveSoloAbiertas() {}

    /*
    6 · historialDelVehiculo   (criterio 7)
    Comprueba GET /vehicles/{id}/alerts da 200 con las dos, también la resuelta con resolvedAt.
    */
    @Test
    void historialDelVehiculo() {}
}
