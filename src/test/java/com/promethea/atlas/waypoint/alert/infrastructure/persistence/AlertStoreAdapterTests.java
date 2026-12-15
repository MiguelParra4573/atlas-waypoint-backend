package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · AlertStoreAdapterTests
Qué es     Prueba de integración del adaptador con Postgres real.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las cinco pruebas pasan. Al terminar, borra este comentario.
Igual a    La preparación de AlertRepositoryTests, en este mismo paquete.
*/
class AlertStoreAdapterTests {

    /*
    0 · Preparación común
    Anota     @Import(TestcontainersConfiguration.class) y @SpringBootTest.
    Campos    @Autowired AlertStoreAdapter, AlertRepository, VehicleRepository y DatabaseCleaner.
    @BeforeEach  limpiar y guardar un vehículo con VehicleRows.nueva: la alerta lo exige.
    */

    /*
    1 · reconocerSoloSiEstaActiva   (camino de error 8, criterio 5)
    Ejecuta   reconocerSiActiva dos veces sobre la misma alerta, con dos usuarios distintos.
    Comprueba true y después false; en la base queda el primer usuario y su hora.
    */
    @Test
    void reconocerSoloSiEstaActiva() {}

    /*
    2 · reconocidaSigueBloqueandoOtraDelMismoTipo   (criterio 3, regla 4)
    Ejecuta   Reconoce una SPEEDING y guarda otra SPEEDING del mismo vehículo.
    Comprueba La segunda falla con DataIntegrityViolationException: reconocida sigue abierta.
    */
    @Test
    void reconocidaSigueBloqueandoOtraDelMismoTipo() {}

    /*
    3 · abiertasSinResueltasYPorFechaDescendente   (criterio 6)
    Prepara   Tres alertas de tipos distintos, una ya resuelta con repositorio.save(a.resuelta(...)).
    Comprueba abiertas(new PageParams(0, 50)) trae las dos abiertas, la más nueva primero;
              contarAbiertas da 2.
    */
    @Test
    void abiertasSinResueltasYPorFechaDescendente() {}

    /*
    4 · historialIncluyeLasCerradas   (criterio 7)
    Comprueba historialDe del vehículo trae las tres, y la resuelta con triggeredAt y resolvedAt.
    */
    @Test
    void historialIncluyeLasCerradas() {}

    /*
    5 · resolverLiberaLaDeduplicacion   (criterio 4, regla 4)
    Ejecuta   Resuelve una SPEEDING con save(a.resuelta(ahora)) y guarda otra SPEEDING.
    Comprueba La segunda se guarda: hay dos filas, una RESOLVED y una ACTIVE.
    Ojo       Prueba el esquema, no quién resuelve: eso es G-WPT-037.
    */
    @Test
    void resolverLiberaLaDeduplicacion() {}
}
