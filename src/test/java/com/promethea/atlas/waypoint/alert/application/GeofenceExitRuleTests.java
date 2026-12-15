package com.promethea.atlas.waypoint.alert.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · GeofenceExitRuleTests
Qué es     Prueba unitaria de la regla GEOFENCE_EXIT, con ZonasDelVehiculo simulado.
Corre con  `./mvnw test -Dtest=GeofenceExitRuleTests`
Terminaste Las tres pruebas pasan. Al terminar, borra este comentario.
Igual a    IngestaDeTelemetriaTests, en telemetry/application.
*/
class GeofenceExitRuleTests {

    /*
    0 · Preparación común
    Campos    mock(ZonasDelVehiculo.class) y la regla con new. Un PosicionEvaluada fijo.
    */

    /*
    1 · fueraDeTodasSusGeocercasHayCandidata   (criterio 1)
    Prepara   zonas.situacion(...) devuelve SituacionEnZona(true, false, null).
    Comprueba expectNextMatches(c -> c.type() == GEOFENCE_EXIT) y verifyComplete().
    */
    @Test
    void fueraDeTodasSusGeocercasHayCandidata() {}

    /*
    2 · dentroDeUnaGeocercaNoHayCandidata
    Prepara   SituacionEnZona(true, true, null).
    Comprueba verifyComplete() sin valores.
    */
    @Test
    void dentroDeUnaGeocercaNoHayCandidata() {}

    /*
    3 · sinGeocercasNoSeEvalua   (criterio 5, camino de error 5)
    Prepara   SituacionEnZona(false, false, null): el vehículo se aleja cuanto quiera.
    Comprueba verifyComplete() sin valores.
    */
    @Test
    void sinGeocercasNoSeEvalua() {}
}
