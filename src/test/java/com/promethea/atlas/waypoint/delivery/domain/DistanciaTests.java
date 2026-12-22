package com.promethea.atlas.waypoint.delivery.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Distancia y radio de un punto, sin Spring. */
class DistanciaTests {

    @Test
    void unGradoDeLatitud() {
        assertThat(Distancia.metros(0, 0, 1, 0)).isCloseTo(111_195, within(10.0));
        assertThat(Distancia.metros(4.75, -74.05, 4.75, -74.05)).isZero();
    }

    @Test
    void contieneSoloDentroDelRadio() {
        Location almacen =
                Location.nueva(
                        "Almacén", new BigDecimal("-12.000000"), new BigDecimal("-77.000000"), 150);

        assertThat(almacen.contiene(-11.999, -77.0)).isTrue();
        assertThat(almacen.contiene(-11.998, -77.0)).isFalse();
    }
}
