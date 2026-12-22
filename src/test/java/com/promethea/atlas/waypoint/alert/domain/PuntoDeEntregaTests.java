package com.promethea.atlas.waypoint.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PuntoDeEntregaTests {

    private final PuntoDeEntrega punto = new PuntoDeEntrega(new PuntoGeo(-12.0, -77.0), 100);

    @Test
    void elCentroEstaCubierto() {
        assertThat(punto.cubre(new PuntoGeo(-12.0, -77.0))).isTrue();
    }

    @Test
    void unosCincuentaMetrosEstanDentroDeUnRadioDeCien() {
        assertThat(punto.cubre(new PuntoGeo(-12.00045, -77.0))).isTrue();
    }

    @Test
    void unosDoscientosMetrosEstanFuera() {
        assertThat(punto.cubre(new PuntoGeo(-12.0018, -77.0))).isFalse();
    }
}
