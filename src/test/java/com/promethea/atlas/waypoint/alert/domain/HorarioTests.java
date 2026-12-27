package com.promethea.atlas.waypoint.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Los bordes de la franja. El 2026-12-14 es lunes; {@code -05:00} es la hora de Ecuador. */
class HorarioTests {

    private static Horario de(DayOfWeek dia, String inicio, String fin) {
        return new Horario(Set.of(dia), LocalTime.parse(inicio), LocalTime.parse(fin));
    }

    @ParameterizedTest(name = "lunes {0}-{1}, {2} -> {3}")
    @CsvSource({
        // Dentro del mismo día: inicio incluido, fin excluido.
        "08:00, 18:00, 2026-12-14T07:59:59-05:00, false",
        "08:00, 18:00, 2026-12-14T08:00:00-05:00, true",
        "08:00, 18:00, 2026-12-14T17:59:59-05:00, true",
        "08:00, 18:00, 2026-12-14T18:00:00-05:00, false",
        // Otro día a la misma hora.
        "08:00, 18:00, 2026-12-15T09:00:00-05:00, false",
        // Cruza la medianoche: pertenece al lunes en que empieza.
        "22:00, 05:00, 2026-12-14T21:59:59-05:00, false",
        "22:00, 05:00, 2026-12-14T22:00:00-05:00, true",
        "22:00, 05:00, 2026-12-14T23:59:59-05:00, true",
        "22:00, 05:00, 2026-12-15T00:00:00-05:00, true",
        "22:00, 05:00, 2026-12-15T04:59:59-05:00, true",
        "22:00, 05:00, 2026-12-15T05:00:00-05:00, false",
        // La madrugada del lunes es del domingo, que no está elegido.
        "22:00, 05:00, 2026-12-14T02:00:00-05:00, false",
        // El martes por la noche no está elegido.
        "22:00, 05:00, 2026-12-15T23:00:00-05:00, false",
        // La posición llega en UTC: 03:00Z del martes son las 22:00 del lunes en Ecuador.
        "22:00, 05:00, 2026-12-15T03:00:00Z, true",
        "22:00, 05:00, 2026-12-15T02:59:59Z, false",
        // Fin a medianoche: hasta el último instante del lunes.
        "22:00, 00:00, 2026-12-14T23:59:59-05:00, true",
        "22:00, 00:00, 2026-12-15T00:00:00-05:00, false"
    })
    void bordesDeLaFranja(String inicio, String fin, OffsetDateTime momento, boolean esperado) {
        assertThat(de(DayOfWeek.MONDAY, inicio, fin).incluye(momento)).isEqualTo(esperado);
    }

    @Test
    void elDomingoPorLaNocheLlegaHastaLaMadrugadaDelLunes() {
        Horario domingo = de(DayOfWeek.SUNDAY, "22:00", "05:00");

        assertThat(domingo.incluye(OffsetDateTime.parse("2026-12-14T02:00:00-05:00"))).isTrue();
    }

    @Test
    void losDiasQuedanDeLunesADomingo() {
        var horario =
                new Horario(
                        Set.of(DayOfWeek.SUNDAY, DayOfWeek.FRIDAY, DayOfWeek.MONDAY),
                        LocalTime.of(8, 0),
                        LocalTime.of(9, 0));

        assertThat(horario.dias())
                .containsExactly(DayOfWeek.MONDAY, DayOfWeek.FRIDAY, DayOfWeek.SUNDAY);
    }

    @Test
    void sinDiasOConInicioIgualAFinNoEsValido() {
        assertThatThrownBy(
                        () ->
                                new Horario(
                                        EnumSet.noneOf(DayOfWeek.class),
                                        LocalTime.of(8, 0),
                                        LocalTime.of(9, 0)))
                .isInstanceOfSatisfying(
                        ReglaDeAlertaInvalidaException.class,
                        e -> assertThat(e.campo()).contains("horario.days"));
        assertThatThrownBy(() -> de(DayOfWeek.MONDAY, "08:00", "08:00"))
                .isInstanceOfSatisfying(
                        ReglaDeAlertaInvalidaException.class,
                        e -> assertThat(e.campo()).contains("horario.end"));
    }
}
