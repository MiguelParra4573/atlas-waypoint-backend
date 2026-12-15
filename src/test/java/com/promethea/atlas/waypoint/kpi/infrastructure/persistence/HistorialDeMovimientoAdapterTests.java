package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · HistorialDeMovimientoAdapterTests
Qué es     Prueba de integración de la lectura de muestras de position (KPIs 2 y 3).
Corre con  `./mvnw test -Dtest=HistorialDeMovimientoAdapterTests` (necesita Podman encendido)
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Igual a    VehicleRepositoryTests, en fleet.
*/
class HistorialDeMovimientoAdapterTests {

    /*
    1 · devuelveLasMuestrasDelRangoOrdenadas
    Prepara   Cinco filas en position de dos vehículos, dos de ellas fuera del rango, insertadas
              desordenadas.
    Ejecuta   muestras(rango).collectList().block().
    Comprueba Solo las tres del rango, ordenadas por vehículo y por ts.
    */
    @Test
    void devuelveLasMuestrasDelRangoOrdenadas() {}

    /*
    2 · conservaLaVelocidadNula
    Prepara   Una fila con speed_kmh nulo.
    Ejecuta   muestras(rango).collectList().block().
    Comprueba speedKmh() es null y no 0.
    */
    @Test
    void conservaLaVelocidadNula() {}
}
