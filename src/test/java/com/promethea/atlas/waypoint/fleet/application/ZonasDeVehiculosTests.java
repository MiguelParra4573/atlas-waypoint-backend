package com.promethea.atlas.waypoint.fleet.application;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · ZonasDeVehiculosTests
Qué es     Prueba unitaria del caso de uso de fleet, con GeocercasVigentesStore simulado.
Corre con  `./mvnw test -Dtest=ZonasDeVehiculosTests`
Terminaste Las cuatro pruebas pasan. Al terminar, borra este comentario.
Igual a    GeofenceServiceTests, en fleet/application.
*/
class ZonasDeVehiculosTests {

    /*
    0 · Preparación común
    Campos    mock(GeocercasVigentesStore.class), el PolygonFormat real y el servicio con new.
              Una Geofence cuadrada de 0,01 grados de lado, con speedLimitKmh 60.
    */

    /*
    1 · sinGeocercasNoTieneZonas   (criterio 5)
    Prepara   vigentesPara(vehicleId) devuelve Flux.empty().
    Comprueba StepVerifier: expectNext(new SituacionEnZonas(false, false, null)).
    */
    @Test
    void sinGeocercasNoTieneZonas() {}

    /*
    2 · dentroDeUnaGeocercaDevuelveSuLimite
    Prepara   Un punto en el centro del cuadrado.
    Comprueba expectNext(new SituacionEnZonas(true, true, 60)).
    */
    @Test
    void dentroDeUnaGeocercaDevuelveSuLimite() {}

    /*
    3 · fueraDeTodasEstaFuera
    Prepara   Un punto a un grado del cuadrado.
    Comprueba expectNext(new SituacionEnZonas(true, false, null)).
    */
    @Test
    void fueraDeTodasEstaFuera() {}

    /*
    4 · unaGeocercaGlobalCubreAUnVehiculoSinFilas   (G-WPT-029)
    Prepara   vigentesPara devuelve una geocerca con fleetWide en true, aunque el vehículo no
              tenga filas en vehicle_geofence.
    Comprueba tieneZonas es true.
    Sin decidir G-WPT-029: qué significa asignar a toda la flota; esta prueba fija solo lo que el
              adaptador ya hace.
    */
    @Test
    void unaGeocercaGlobalCubreAUnVehiculoSinFilas() {}
}
