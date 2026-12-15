package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · AlertasPorVehiculoAdapterTests
Qué es     Prueba de integración de la lectura de alertas, con Postgres real.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Pista      Inserta las alertas con SQL: INSERT INTO alert (vehicle_id, type, severity, status,
           triggered_at, last_seen_at) VALUES (...). Los valores válidos de type, severity y
           status están en los CHECK del changeSet 001.
*/
class AlertasPorVehiculoAdapterTests {

    /*
    1 · ordenadasDeLaMasNuevaALaMasVieja   (etapa 6)
    Prepara   Tres alertas del vehículo, una RESOLVED, con triggered_at distintos, y una de otro.
    Comprueba Vuelven las tres del vehículo, la más nueva primero, abiertas y cerradas.
    */
    @Test
    void ordenadasDeLaMasNuevaALaMasVieja() {}

    /*
    2 · sinAlertasDaVacio
    Comprueba Un vehículo sin alertas devuelve un Flux vacío.
    */
    @Test
    void sinAlertasDaVacio() {}
}
