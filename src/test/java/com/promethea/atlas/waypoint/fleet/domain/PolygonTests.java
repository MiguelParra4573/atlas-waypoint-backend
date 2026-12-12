package com.promethea.atlas.waypoint.fleet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class PolygonTests {

    private static final Vertex A = new Vertex(0, 0);
    private static final Vertex B = new Vertex(0, 10);
    private static final Vertex C = new Vertex(10, 10);

    private final Polygon cuadrado = new Polygon(List.of(A, B, C, new Vertex(10, 0)));

    /*
     * Forma de U: la abertura ocupa lat 3..10 y lon 3..7, y queda fuera del polígono.
     *
     *   lat 10  +--+     +--+
     *           |  |     |  |
     *   lat 3   |  +-----+  |
     *           |           |
     *   lat 0   +-----------+
     *       lon 0  3     7  10
     */
    private final Polygon u =
            new Polygon(
                    List.of(
                            new Vertex(0, 0),
                            new Vertex(10, 0),
                            new Vertex(10, 3),
                            new Vertex(3, 3),
                            new Vertex(3, 7),
                            new Vertex(10, 7),
                            new Vertex(10, 10),
                            new Vertex(0, 10)));

    @Test
    void puntoDentroYPuntoFueraDanResultadosOpuestos() {
        assertThat(cuadrado.contiene(new Vertex(5, 5))).isTrue();
        assertThat(cuadrado.contiene(new Vertex(15, 5))).isFalse();
    }

    @Test
    void puntoSobreElBordeCuentaComoDentro() {
        assertThat(cuadrado.contiene(new Vertex(0, 5))).isTrue();
    }

    @Test
    void puntoSobreUnVerticeCuentaComoDentro() {
        assertThat(cuadrado.contiene(new Vertex(10, 10))).isTrue();
    }

    @Test
    void dosVerticesSeRechazan() {
        assertThatThrownBy(() -> new Polygon(List.of(A, B)))
                .isInstanceOf(InvalidPolygonException.class);
    }

    @Test
    void anilloCerradoSeNormaliza() {
        Polygon cerrado = new Polygon(List.of(A, B, C, A));

        assertThat(cerrado.vertices()).hasSize(3);
        assertThat(cerrado).isEqualTo(new Polygon(List.of(A, B, C)));
    }

    @Test
    void anilloCerradoConDosDistintosSeRechaza() {
        assertThatThrownBy(() -> new Polygon(List.of(A, B, A)))
                .isInstanceOf(InvalidPolygonException.class);
    }

    @Test
    void latitudFueraDeRangoSeRechaza() {
        assertThatThrownBy(() -> new Vertex(95, 0))
                .isInstanceOf(InvalidPolygonException.class)
                .hasMessageContaining("95");
    }

    @Test
    void poligonoConcavoNoCuentaElHueco() {
        assertThat(u.contiene(new Vertex(6, 5))).as("dentro de la abertura").isFalse();
        assertThat(u.contiene(new Vertex(1, 5))).as("en la base").isTrue();
        assertThat(u.contiene(new Vertex(6, 1))).as("en el brazo izquierdo").isTrue();
        assertThat(u.contiene(new Vertex(3, 1)))
                .as("a la altura de dos vértices, dentro del brazo")
                .isTrue();
    }
}
