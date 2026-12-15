package com.promethea.atlas.waypoint.kpi.domain;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · CumplimientoDeEntregasTests
Qué es     Prueba unitaria de la fórmula del KPI 1, sin Spring.
Corre con  `./mvnw test -Dtest=CumplimientoDeEntregasTests`
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Pista      Para decimales: assertThat(x).isCloseTo(66.67, within(0.01)).
*/
class CumplimientoDeEntregasTests {

    /*
    1 · sinEntregasCerradasEsCero   (criterio 4)
    Comprueba new CumplimientoDeEntregas(0, 0).porcentaje() es 0, sin excepción.
    */
    @Test
    void sinEntregasCerradasEsCero() {}

    /*
    2 · dosDeTresEsDosTercios
    Comprueba new CumplimientoDeEntregas(2, 3).porcentaje() cerca de 66,67: la división no es
              entera.
    */
    @Test
    void dosDeTresEsDosTercios() {}
}
