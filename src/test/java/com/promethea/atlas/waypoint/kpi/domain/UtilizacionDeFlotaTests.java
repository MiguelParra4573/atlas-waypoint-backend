package com.promethea.atlas.waypoint.kpi.domain;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · UtilizacionDeFlotaTests
Qué es     Prueba unitaria de la fórmula del KPI 4, sin Spring.
Corre con  `./mvnw test -Dtest=UtilizacionDeFlotaTests`
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Pista      Para decimales: assertThat(x).isCloseTo(75.0, within(0.01)).
*/
class UtilizacionDeFlotaTests {

    /*
    1 · sinFlotaOperativaEsCero   (regla 5)
    Ejecuta   new UtilizacionDeFlota(0, 0).porcentaje().
    Comprueba El resultado es 0, sin excepción.
    */
    @Test
    void sinFlotaOperativaEsCero() {}

    /*
    2 · tresDeCuatroEsSetentaYCinco
    Ejecuta   new UtilizacionDeFlota(3, 4).porcentaje().
    Comprueba El resultado es 75.
    */
    @Test
    void tresDeCuatroEsSetentaYCinco() {}
}
