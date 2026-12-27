package com.promethea.atlas.waypoint.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import org.junit.jupiter.api.Test;

class FeriadoTests {

    private static final LocalDate DIA = LocalDate.of(2028, 2, 29);

    @Test
    void recortaElNombreYAdmiteUnBisiesto() {
        Feriado feriado = Feriado.nuevo(DIA, "  Carnaval  ", ClaseDeFeriado.FERIADO);

        assertThat(feriado.nombre()).isEqualTo("Carnaval");
        assertThat(feriado.fecha()).isEqualTo(DIA);
    }

    @Test
    void rechazaNombreVacioOLargo() {
        assertThatThrownBy(() -> Feriado.nuevo(DIA, "   ", ClaseDeFeriado.FERIADO))
                .isInstanceOf(FeriadoInvalidoException.class);
        assertThatThrownBy(() -> Feriado.nuevo(DIA, "a".repeat(121), ClaseDeFeriado.FERIADO))
                .isInstanceOf(FeriadoInvalidoException.class);
    }

    @Test
    void rechazaUnAnioFueraDeRango() {
        assertThatThrownBy(
                        () -> Feriado.nuevo(LocalDate.of(2101, 1, 1), "X", ClaseDeFeriado.FERIADO))
                .isInstanceOf(FeriadoInvalidoException.class);
    }
}
