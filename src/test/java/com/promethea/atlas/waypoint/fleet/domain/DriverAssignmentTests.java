package com.promethea.atlas.waypoint.fleet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class DriverAssignmentTests {

    private static final OffsetDateTime INICIO = OffsetDateTime.parse("2026-12-01T08:00:00Z");

    private final DriverAssignment vigente =
            DriverAssignment.nueva(UUID.randomUUID(), UUID.randomUUID(), INICIO);

    @Test
    void conductorSinDocumentoEsValido() {
        assertThatCode(() -> Driver.nuevo("Ana Gómez", null)).doesNotThrowAnyException();
    }

    @Test
    void conductorConNombreEnBlancoSeRechaza() {
        assertThatThrownBy(() -> Driver.nuevo("  ", null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void cerrarConFinPosteriorDejaDeSerVigente() {
        OffsetDateTime fin = INICIO.plusHours(8);

        DriverAssignment cerrada = vigente.cerrada(fin);

        assertThat(cerrada.endedAt()).isEqualTo(fin);
        assertThat(cerrada.vigente()).isFalse();
        assertThat(vigente.vigente()).isTrue();
    }

    @Test
    void cerrarConFinAnteriorAlInicioSeRechaza() {
        assertThatThrownBy(() -> vigente.cerrada(INICIO.minusHours(1)))
                .isInstanceOf(InvalidAssignmentPeriodException.class);
    }

    @Test
    void cerrarDosVecesSeRechaza() {
        DriverAssignment cerrada = vigente.cerrada(INICIO.plusHours(8));

        assertThatThrownBy(() -> cerrada.cerrada(INICIO.plusHours(9)))
                .isInstanceOf(InvalidAssignmentPeriodException.class);
    }
}
