package com.promethea.atlas.waypoint.common.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class CoordenadasEcuadorTests {

    @Test
    void quitoEstaDentro() {
        assertThat(CoordenadasEcuador.contiene(-0.18, -78.47)).isTrue();
    }

    @Test
    void losBordesCuentanComoDentro() {
        assertThat(CoordenadasEcuador.contiene(-5.02, -81.1)).isTrue();
        assertThat(CoordenadasEcuador.contiene(1.46, -75.18)).isTrue();
    }

    @Test
    void bogotaEstaFuera() {
        assertThat(CoordenadasEcuador.latitudValida(4.6)).isFalse();
        assertThat(CoordenadasEcuador.longitudValida(-74.08)).isFalse();
        assertThat(CoordenadasEcuador.contiene(4.6, -74.08)).isFalse();
    }

    @Test
    void nanNoEsCoordenada() {
        assertThat(CoordenadasEcuador.latitudValida(Double.NaN)).isFalse();
    }
}
