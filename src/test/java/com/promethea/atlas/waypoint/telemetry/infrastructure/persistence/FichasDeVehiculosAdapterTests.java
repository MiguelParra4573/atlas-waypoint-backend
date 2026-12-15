package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · FichasDeVehiculosAdapterTests
Qué es     Prueba de integración de la consulta del panel, con Postgres real.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las tres pruebas pasan. Al terminar, borra este comentario.
Igual a    FlotaConocidaAdapterTests, en este paquete.
*/
class FichasDeVehiculosAdapterTests {

    /*
    0 · Preparación común
    Anota     @Import(TestcontainersConfiguration.class) y @SpringBootTest.
    Campos    @Autowired FichasDeVehiculosAdapter, DatabaseCleaner y DatabaseClient.
    @BeforeEach  limpiar() y un vehículo insertado con db.sql("INSERT INTO vehicle ...").
    Pista     Inserta con SQL y no con los repositorios de fleet o delivery: esta prueba vive en
              telemetry y ArquitecturaTests no la deja importarlos.
    */

    /*
    1 · traeLaEntregaActivaYElConductor   (criterio 6)
    Prepara   Una ubicación de origen y otra de destino, una entrega IN_TRANSIT del vehículo, otra
              DELIVERED, un conductor y su driver_assignment con ended_at nulo.
    Comprueba La ficha trae la entrega IN_TRANSIT y el conductor, con su nombre.
    */
    @Test
    void traeLaEntregaActivaYElConductor() {}

    /*
    2 · sinEntregaNiConductorLosDejaNulos   (criterio 6)
    Comprueba Con solo el vehículo, la ficha llega con entrega y conductor null: no queda vacía.
    */
    @Test
    void sinEntregaNiConductorLosDejaNulos() {}

    /*
    3 · vehiculoInexistenteDaVacio   (camino de error 3)
    Comprueba buscar(UUID.randomUUID()) termina vacío: StepVerifier...verifyComplete() sin valores.
    */
    @Test
    void vehiculoInexistenteDaVacio() {}
}
