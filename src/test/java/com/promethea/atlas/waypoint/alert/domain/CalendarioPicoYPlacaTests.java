package com.promethea.atlas.waypoint.alert.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/**
 * El calendario con los valores sembrados. La semana del 14 de diciembre de 2026 no tiene feriados.
 */
class CalendarioPicoYPlacaTests {

    private static final LocalDate LUNES = LocalDate.of(2026, 12, 14);

    private static FranjaHoraria franja(String inicio, String fin) {
        return new FranjaHoraria(LocalTime.parse(inicio), LocalTime.parse(fin));
    }

    private static final CalendarioPicoYPlaca CALENDARIO =
            new CalendarioPicoYPlaca(
                    List.of(franja("16:00", "20:00"), franja("06:00", "09:30")),
                    Map.of(
                            DayOfWeek.MONDAY, Set.of(1, 2),
                            DayOfWeek.TUESDAY, Set.of(3, 4),
                            DayOfWeek.WEDNESDAY, Set.of(5, 6),
                            DayOfWeek.THURSDAY, Set.of(7, 8),
                            DayOfWeek.FRIDAY, Set.of(9, 0)));

    @ParameterizedTest(name = "{0} rige={1}")
    @CsvSource({
        "05:59,false",
        "06:00,true",
        "09:29,true",
        "09:30,false",
        "16:00,true",
        "19:59,true",
        "20:00,false"
    })
    void laFranjaIncluyeElInicioYExcluyeElFin(String hora, boolean rige) {
        assertThat(CALENDARIO.rige(LUNES, LocalTime.parse(hora), false)).isEqualTo(rige);
    }

    @ParameterizedTest(name = "{0} placa {1} restringida={2}")
    @CsvSource({
        "2026-12-14,PBA1231,true",
        "2026-12-14,PBA1232,true",
        "2026-12-14,PBA1233,false",
        "2026-12-15,PBA1233,true",
        "2026-12-15,PBA1234,true",
        "2026-12-15,PBA1235,false",
        "2026-12-16,PBA1235,true",
        "2026-12-16,PBA1236,true",
        "2026-12-16,PBA1237,false",
        "2026-12-17,PBA1237,true",
        "2026-12-17,PBA1238,true",
        "2026-12-17,PBA1239,false",
        "2026-12-18,PBA1239,true",
        "2026-12-18,PBA1230,true",
        "2026-12-18,PBA1231,false",
        "2026-12-19,PBA1231,false",
        "2026-12-20,PBA1230,false"
    })
    void cadaDiaTieneSusDigitos(LocalDate fecha, String placa, boolean restringida) {
        assertThat(CALENDARIO.restringe(placa, fecha, false)).isEqualTo(restringida);
    }

    @Test
    void elDiaLibreNoRestringeNiRige() {
        assertThat(CALENDARIO.digitosDe(LUNES, true)).isEmpty();
        assertThat(CALENDARIO.restringe("PBA1231", LUNES, true)).isFalse();
        assertThat(CALENDARIO.rige(LUNES, LocalTime.of(7, 0), true)).isFalse();
    }

    @Test
    void cuentaElUltimoDigitoAunqueLaPlacaTermineEnLetra() {
        assertThat(CALENDARIO.restringe("IA-12B", LUNES, false)).isTrue();
        assertThat(CALENDARIO.restringe("ABC", LUNES, false)).isFalse();
    }

    @Test
    void admiteHastaDomingoYOmiteLosDiasSinDigitos() {
        var calendario =
                new CalendarioPicoYPlaca(
                        List.of(franja("06:00", "09:30")),
                        Map.of(DayOfWeek.SUNDAY, Set.of(1), DayOfWeek.MONDAY, Set.of()));

        assertThat(calendario.restringe("PBA1231", LUNES.plusDays(6), false)).isTrue();
        assertThat(calendario.digitosPorDia()).containsOnlyKeys(DayOfWeek.SUNDAY);
    }

    @Test
    void lasFranjasQuedanOrdenadas() {
        assertThat(CALENDARIO.franjas())
                .containsExactly(franja("06:00", "09:30"), franja("16:00", "20:00"));
    }

    @Test
    void rechazaFranjasInvalidas() {
        assertThatThrownBy(() -> franja("09:00", "09:00"))
                .isInstanceOf(PicoYPlacaInvalidaException.class);
        assertThatThrownBy(() -> new CalendarioPicoYPlaca(List.of(), Map.of()))
                .isInstanceOf(PicoYPlacaInvalidaException.class);
        assertThatThrownBy(
                        () ->
                                new CalendarioPicoYPlaca(
                                        List.of(franja("06:00", "09:00"), franja("08:59", "10:00")),
                                        Map.of()))
                .isInstanceOf(PicoYPlacaInvalidaException.class);
        var siete = new ArrayList<FranjaHoraria>();
        for (int hora = 1; hora <= 7; hora++) {
            siete.add(new FranjaHoraria(LocalTime.of(hora, 0), LocalTime.of(hora, 30)));
        }
        assertThatThrownBy(() -> new CalendarioPicoYPlaca(siete, Map.of()))
                .isInstanceOf(PicoYPlacaInvalidaException.class);
    }

    @Test
    void dosFranjasQueSeTocanNoSeSolapan() {
        var calendario =
                new CalendarioPicoYPlaca(
                        List.of(franja("06:00", "09:00"), franja("09:00", "10:00")), Map.of());

        assertThat(calendario.franjas()).hasSize(2);
    }

    @Test
    void rechazaDigitosFueraDeRango() {
        assertThatThrownBy(
                        () ->
                                new CalendarioPicoYPlaca(
                                        List.of(franja("06:00", "09:30")),
                                        Map.of(DayOfWeek.MONDAY, Set.of(10))))
                .isInstanceOf(PicoYPlacaInvalidaException.class);
    }
}
