package com.promethea.atlas.waypoint.kpi.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/** Prueba unitaria de la fórmula del KPI 4, sin Spring. */
class UtilizacionDeFlotaTests {

    @Test
    void sinFlotaOperativaEsCero() {
        assertThat(new UtilizacionDeFlota(0, 0).porcentaje()).isZero();
    }

    @Test
    void tresDeCuatroEsSetentaYCinco() {
        assertThat(new UtilizacionDeFlota(3, 4).porcentaje()).isCloseTo(75.0, within(0.01));
    }
}
