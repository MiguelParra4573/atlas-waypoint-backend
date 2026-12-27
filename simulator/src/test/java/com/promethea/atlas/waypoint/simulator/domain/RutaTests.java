package com.promethea.atlas.waypoint.simulator.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class RutaTests {

    private static final PuntoDeRuta A = new PuntoDeRuta(0, 0);
    private static final PuntoDeRuta B = new PuntoDeRuta(1, 0);

    @Test
    void rutaConMenosDeDosPuntosFalla() {
        assertThatThrownBy(() -> new Ruta("corta", List.of(A)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("corta");
        assertThatThrownBy(() -> new Ruta("vacia", List.of()))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Ruta(" ", List.of(A, B)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void esCerradaSiTerminaDondeEmpieza() {
        assertThat(new Ruta("circuito", List.of(A, B, A)).esCerrada()).isTrue();
        assertThat(new Ruta("abierta", List.of(A, B)).esCerrada()).isFalse();
    }

    @Test
    void laRutaNoCambiaDesdeAfuera() {
        List<PuntoDeRuta> puntos = new ArrayList<>(List.of(A, B));
        Ruta ruta = new Ruta("norte", puntos);

        puntos.add(new PuntoDeRuta(2, 0));

        assertThat(ruta.puntos()).containsExactly(A, B);
    }
}
