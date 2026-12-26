package com.promethea.atlas.waypoint.fleet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class ExencionPicoPlacaTests {

    private static final LocalDate HASTA = LocalDate.of(2028, 2, 29);

    @Test
    void elUltimoDiaEstaIncluidoYElSiguienteVence() {
        var exencion = new ExencionPicoPlaca("  Salvoconducto ", HASTA);

        assertThat(exencion.reason()).isEqualTo("Salvoconducto");
        assertThat(exencion.vigenteEn(HASTA.minusDays(1))).isTrue();
        assertThat(exencion.vigenteEn(HASTA)).isTrue();
        assertThat(exencion.vigenteEn(HASTA.plusDays(1))).isFalse();
    }

    @Test
    void sinFechaNoVence() {
        assertThat(new ExencionPicoPlaca("7", null).vigenteEn(LocalDate.of(2099, 1, 1))).isTrue();
    }

    @Test
    void rechazaUnMotivoSinContenidoODemasiadoLargo() {
        for (String motivo : new String[] {"", "  ", "--", "a".repeat(121)}) {
            assertThatThrownBy(() -> new ExencionPicoPlaca(motivo, null))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }
}
