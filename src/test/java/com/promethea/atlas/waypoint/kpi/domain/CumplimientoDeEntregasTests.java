package com.promethea.atlas.waypoint.kpi.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/** Prueba unitaria de la fórmula del KPI 1, sin Spring. */
class CumplimientoDeEntregasTests {

    @Test
    void sinEntregasCerradasEsCero() {
        assertThat(new CumplimientoDeEntregas(0, 0).porcentaje()).isZero();
    }

    @Test
    void dosDeTresEsDosTercios() {
        assertThat(new CumplimientoDeEntregas(2, 3).porcentaje()).isCloseTo(66.67, within(0.01));
    }
}
