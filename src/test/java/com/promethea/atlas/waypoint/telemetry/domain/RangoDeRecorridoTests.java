package com.promethea.atlas.waypoint.telemetry.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.Test;

/** Cómo se resuelve el rango del recorrido, sin Spring. */
class RangoDeRecorridoTests {

    private static final OffsetDateTime AHORA = OffsetDateTime.parse("2026-12-15T10:00:00Z");
    private static final Duration DOS_HORAS = Duration.ofHours(2);

    @Test
    void sinRangoCubreLasUltimasDosHoras() {
        RangoDeRecorrido rango = RangoDeRecorrido.resolver(null, null, AHORA, DOS_HORAS, null);

        assertThat(rango.desde()).isEqualTo(AHORA.minusHours(2));
        assertThat(rango.hasta()).isEqualTo(AHORA);
    }

    @Test
    void conSoloDesdeTerminaAhora() {
        RangoDeRecorrido rango =
                RangoDeRecorrido.resolver(AHORA.minusHours(5), null, AHORA, DOS_HORAS, null);

        assertThat(rango.desde()).isEqualTo(AHORA.minusHours(5));
        assertThat(rango.hasta()).isEqualTo(AHORA);
    }

    @Test
    void rangoInvertidoFalla() {
        assertThatThrownBy(
                        () ->
                                RangoDeRecorrido.resolver(
                                        AHORA, AHORA.minusHours(1), AHORA, DOS_HORAS, null))
                .isInstanceOf(RangoInvalidoException.class);
        assertThatThrownBy(() -> RangoDeRecorrido.resolver(AHORA, AHORA, AHORA, DOS_HORAS, null))
                .isInstanceOf(RangoInvalidoException.class);
    }

    @Test
    void rangoQuePasaDelMaximoFalla() {
        // El máximo real no existe (G-WPT-041): se prueba el mecanismo con uno de prueba.
        assertThatThrownBy(
                        () ->
                                RangoDeRecorrido.resolver(
                                        AHORA.minusHours(3), AHORA, AHORA, DOS_HORAS, DOS_HORAS))
                .isInstanceOf(RangoInvalidoException.class);
    }

    @Test
    void sinMaximoAceptaCualquierRango() {
        assertThatCode(
                        () ->
                                RangoDeRecorrido.resolver(
                                        AHORA.minusDays(30), AHORA, AHORA, DOS_HORAS, null))
                .doesNotThrowAnyException();
    }
}
