package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · EntregasCerradasAdapterTests
Qué es     Prueba de integración del KPI 1 contra un Postgres de verdad (contenedor de pruebas).
Corre con  `./mvnw test -Dtest=EntregasCerradasAdapterTests` (necesita Podman encendido)
Terminaste Las tres pruebas pasan. Al terminar, borra este comentario.
Igual a    VehicleRepositoryTests, en fleet: mismo arranque de base y misma forma de insertar filas.
*/
class EntregasCerradasAdapterTests {

    /*
    1 · calculaElCumplimientoDeEntregas   (criterios 1 y 3, regla 4)
    Prepara   Tres entregas DELIVERED dentro del rango: dos con actual_arrival_at <= planned_end y
              una que pasó por DELAYED y llegó después de planned_end.
    Ejecuta   cumplimiento(rango).block().
    Comprueba aTiempo es 2 y cerradas es 3: la retrasada no cuenta en el numerador.
    */
    @Test
    void calculaElCumplimientoDeEntregas() {}

    /*
    2 · ignoraLasAbiertasYLasDeFueraDelRango
    Prepara   Una entrega IN_TRANSIT y una DELIVERED con llegada antes de `desde`.
    Ejecuta   cumplimiento(rango).block().
    Comprueba cerradas no las cuenta.
    */
    @Test
    void ignoraLasAbiertasYLasDeFueraDelRango() {}

    /*
    3 · sinEntregasDevuelveCeros   (criterio 4)
    Prepara   Ninguna fila en delivery.
    Ejecuta   cumplimiento(rango).block().
    Comprueba (0, 0) y no un Mono vacío: count(*) siempre devuelve una fila.
    */
    @Test
    void sinEntregasDevuelveCeros() {}
}
