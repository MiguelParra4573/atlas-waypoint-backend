package com.promethea.atlas.waypoint.fleet.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class PolygonSinCrucesTests {

    @Test
    void cuadradoYFormaDeUNoSeCruzan() {
        assertThatCode(
                        () ->
                                new Polygon(
                                                List.of(
                                                        new Vertex(0, 0),
                                                        new Vertex(0, 10),
                                                        new Vertex(10, 10),
                                                        new Vertex(10, 0)))
                                        .exigirSinCruces())
                .doesNotThrowAnyException();
        assertThatCode(
                        () ->
                                new Polygon(
                                                List.of(
                                                        new Vertex(0, 0),
                                                        new Vertex(10, 0),
                                                        new Vertex(10, 3),
                                                        new Vertex(3, 3),
                                                        new Vertex(3, 7),
                                                        new Vertex(10, 7),
                                                        new Vertex(10, 10),
                                                        new Vertex(0, 10)))
                                        .exigirSinCruces())
                .doesNotThrowAnyException();
    }

    @Test
    void triangulosNuncaSeCruzan() {
        assertThatCode(
                        () ->
                                new Polygon(
                                                List.of(
                                                        new Vertex(0, 0),
                                                        new Vertex(0, 10),
                                                        new Vertex(10, 10)))
                                        .exigirSinCruces())
                .doesNotThrowAnyException();
    }

    @Test
    void unMonoSeRechazaConElCampoPolygon() {
        Polygon mono =
                new Polygon(
                        List.of(
                                new Vertex(0, 0),
                                new Vertex(10, 10),
                                new Vertex(10, 0),
                                new Vertex(0, 10)));

        assertThatThrownBy(mono::exigirSinCruces)
                .isInstanceOf(InvalidPolygonException.class)
                .hasMessageContaining("cruzarse");
        assertThatThrownBy(mono::exigirSinCruces)
                .extracting(e -> ((InvalidPolygonException) e).campo().orElseThrow())
                .isEqualTo("polygon");
    }

    @Test
    void ladosQueSoloSeTocanTambienSeRechazan() {
        // Un vértice cae sobre un lado no contiguo.
        Polygon toca =
                new Polygon(
                        List.of(
                                new Vertex(0, 0),
                                new Vertex(0, 10),
                                new Vertex(10, 10),
                                new Vertex(10, 0),
                                new Vertex(0, 5),
                                new Vertex(5, 5)));

        assertThatThrownBy(toca::exigirSinCruces).isInstanceOf(InvalidPolygonException.class);
    }
}
