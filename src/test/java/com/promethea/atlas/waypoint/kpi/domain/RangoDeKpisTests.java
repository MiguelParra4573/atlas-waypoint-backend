package com.promethea.atlas.waypoint.kpi.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

/** Prueba unitaria del rango y de su resolución por defecto. */
class RangoDeKpisTests {

    private static final OffsetDateTime DESDE = OffsetDateTime.parse("2026-12-15T00:00:00Z");
    private static final ZoneId ECUADOR = ZoneId.of("America/Guayaquil");
    private static final Duration MAXIMO = Duration.ofDays(31);
    // 2026-12-22 03:00 UTC = 2026-12-21 22:00 en Guayaquil (UTC-5): el día operativo es el 21.
    private static final Instant AHORA = Instant.parse("2026-12-22T03:00:10Z");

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

    @Test
    void sinDesdeNiHastaEsElDiaOperativoActual() {
        RangoDeKpis rango = RangoDeKpis.resolver(null, null, AHORA, ECUADOR, MAXIMO);

        assertThat(rango.desde()).isEqualTo(OffsetDateTime.parse("2026-12-21T05:00:00Z"));
        assertThat(rango.hasta()).isEqualTo(OffsetDateTime.parse("2026-12-22T03:00:30Z"));
    }

    @Test
    void peticionesSeguidasComparteClaveDeCache() {
        Instant mas = Instant.parse("2026-12-22T03:00:25Z");

        assertThat(RangoDeKpis.resolver(null, null, mas, ECUADOR, MAXIMO))
                .isEqualTo(RangoDeKpis.resolver(null, null, AHORA, ECUADOR, MAXIMO));
    }

    @Test
    void elRangoPedidoSeRespeta() {
        OffsetDateTime hasta = DESDE.plusDays(31);

        assertThat(RangoDeKpis.resolver(DESDE, hasta, AHORA, ECUADOR, MAXIMO))
                .isEqualTo(new RangoDeKpis(DESDE, hasta));
    }

    @Test
    void masDelMaximoFalla() {
        assertThatThrownBy(
                        () ->
                                RangoDeKpis.resolver(
                                        DESDE,
                                        DESDE.plusDays(31).plusSeconds(1),
                                        AHORA,
                                        ECUADOR,
                                        MAXIMO))
                .isInstanceOf(RangoInvalidoException.class);
    }

    @Test
    void hastaIgualOAnteriorADesdeFalla() {
        assertThatThrownBy(() -> RangoDeKpis.resolver(DESDE, DESDE, AHORA, ECUADOR, MAXIMO))
                .isInstanceOf(RangoInvalidoException.class);
        assertThatThrownBy(
                        () ->
                                RangoDeKpis.resolver(
                                        DESDE, DESDE.minusDays(1), AHORA, ECUADOR, MAXIMO))
                .isInstanceOf(RangoInvalidoException.class);
    }
}
