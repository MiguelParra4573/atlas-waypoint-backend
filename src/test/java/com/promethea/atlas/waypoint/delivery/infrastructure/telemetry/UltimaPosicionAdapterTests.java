package com.promethea.atlas.waypoint.delivery.infrastructure.telemetry;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · UltimaPosicionAdapterTests
Qué es     Prueba de integración del adaptador contra Postgres real.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Igual a    RefreshTokenStoreAdapterTests, en security.
*/
class UltimaPosicionAdapterTests {

    /*
    0 · Preparación común
    Anota     @Import(TestcontainersConfiguration.class) y @SpringBootTest.
    Campos    @Autowired UltimaPosicionAdapter, DatabaseClient, VehicleRepository y DatabaseCleaner.
    @BeforeEach  limpiar y guardar un vehículo: position exige que vehicle_id exista.
    */

    /*
    1 · devuelveLaMasReciente
    Prepara   Tres filas de position del vehículo con ts distintos, insertadas en desorden.
    Comprueba de(vehicleId) devuelve la de ts mayor, con su lat y lon.
    */
    @Test
    void devuelveLaMasReciente() {}

    /*
    2 · sinPosicionesDevuelveVacio
    Comprueba StepVerifier.create(adaptador.de(otroVehiculo)).verifyComplete().
    */
    @Test
    void sinPosicionesDevuelveVacio() {}
}
