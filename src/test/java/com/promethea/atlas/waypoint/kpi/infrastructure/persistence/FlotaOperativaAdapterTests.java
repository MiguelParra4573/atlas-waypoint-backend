package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · FlotaOperativaAdapterTests
Qué es     Prueba de integración del KPI 4 contra un Postgres de verdad (contenedor de pruebas).
Corre con  `./mvnw test -Dtest=FlotaOperativaAdapterTests` (necesita Podman encendido)
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Igual a    VehicleRepositoryTests, en fleet.
*/
class FlotaOperativaAdapterTests {

    /*
    1 · findOperativosExcluyeLosRetirados   (criterio 5, regla 3)
    Prepara   Cuatro vehículos: dos ACTIVE, uno IDLE y uno DECOMMISSIONED.
    Ejecuta   utilizacion().block().
    Comprueba enUso es 2 y operativos es 3: el retirado no entra en el denominador.
    */
    @Test
    void findOperativosExcluyeLosRetirados() {}

    /*
    2 · sinVehiculosDevuelveCeros
    Prepara   La tabla vehicle vacía.
    Ejecuta   utilizacion().block().
    Comprueba (0, 0): count(*) siempre devuelve una fila.
    */
    @Test
    void sinVehiculosDevuelveCeros() {}
}
