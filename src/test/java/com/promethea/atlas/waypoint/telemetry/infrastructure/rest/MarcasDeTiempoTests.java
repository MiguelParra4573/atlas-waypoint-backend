package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class MarcasDeTiempoTests {

    private static final Instant ESPERADA = Instant.parse("2026-12-20T10:00:00Z");

    @Test
    void segundosYMilisegundosDesdeLaEpoca() {
        assertThat(MarcasDeTiempo.aInstante("1797760800")).isEqualTo(ESPERADA);
        assertThat(MarcasDeTiempo.aInstante("1797760800000")).isEqualTo(ESPERADA);
        assertThat(MarcasDeTiempo.aInstante("1797760800.5")).isEqualTo(ESPERADA.plusMillis(500));
    }

    @Test
    void iso8601ConYSinZona() {
        assertThat(MarcasDeTiempo.aInstante("2026-12-20T10:00:00Z")).isEqualTo(ESPERADA);
        assertThat(MarcasDeTiempo.aInstante("2026-12-20T10:00:00.000Z")).isEqualTo(ESPERADA);
        assertThat(MarcasDeTiempo.aInstante("2026-12-20T05:00:00-05:00")).isEqualTo(ESPERADA);
        assertThat(MarcasDeTiempo.aInstante("2026-12-20T10:00:00")).isEqualTo(ESPERADA);
    }

    @Test
    void formatoConEspacioEnUtc() {
        assertThat(MarcasDeTiempo.aInstante("2026-12-20 10:00:00")).isEqualTo(ESPERADA);
    }

    @Test
    void loQueNoSeEntiendeEs422() {
        assertThatThrownBy(() -> MarcasDeTiempo.aInstante("ayer"))
                .isInstanceOf(LecturaInvalidaException.class);
        assertThatThrownBy(() -> MarcasDeTiempo.aInstante("2026-13-45T10:00:00Z"))
                .isInstanceOf(LecturaInvalidaException.class);
    }
}
