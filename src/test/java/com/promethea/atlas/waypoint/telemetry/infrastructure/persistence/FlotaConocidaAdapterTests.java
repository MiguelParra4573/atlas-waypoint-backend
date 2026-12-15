package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · FlotaConocidaAdapterTests
Qué es     Prueba de integración del adaptador con Postgres real.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Igual a    RefreshTokenStoreAdapterTests, en security/infrastructure/persistence.
*/
class FlotaConocidaAdapterTests {

    /*
    0 · Preparación común
    Anota     @Import(TestcontainersConfiguration.class) y @SpringBootTest.
    Campos    @Autowired FlotaConocidaAdapter, VehicleRepository y DatabaseCleaner.
    @BeforeEach  limpiador.limpiar() y guardar un vehículo.
    */

    /*
    1 · elVehiculoGuardadoExiste
    Comprueba existe con su id da true.
    */
    @Test
    void elVehiculoGuardadoExiste() {}

    /*
    2 · unIdInventadoNoExiste   (camino de error 2)
    Comprueba existe con UUID.randomUUID() da false, no vacío.
    */
    @Test
    void unIdInventadoNoExiste() {}
}
