package com.promethea.atlas.waypoint.kpi.domain;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

/** Prueba unitaria del rango. */
class RangoDeKpisTests {

    private static final OffsetDateTime DESDE = OffsetDateTime.parse("2026-12-15T00:00:00Z");

    @Test
    void unRangoAlRevesFalla() {
        assertThatThrownBy(() -> new RangoDeKpis(DESDE, DESDE.minusHours(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RangoDeKpis(DESDE, DESDE))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void unDiaEsValido() {
        assertThatCode(() -> new RangoDeKpis(DESDE, OffsetDateTime.parse("2026-12-16T00:00:00Z")))
                .doesNotThrowAnyException();
    }
}
