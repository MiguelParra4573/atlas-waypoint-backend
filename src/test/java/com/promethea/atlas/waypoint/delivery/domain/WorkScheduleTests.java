package com.promethea.atlas.waypoint.delivery.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.promethea.atlas.waypoint.common.ValidacionMultipleException;
import com.promethea.atlas.waypoint.common.ValidacionMultipleException.ErrorDeCampo;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class WorkScheduleTests {

    private static final LocalDate LUNES = LocalDate.of(2027, 1, 4);

    @Test
    void elMargenSeDescuentaAntesDelCierre() {
        WorkdayHours jornada = WorkSchedule.inicial().para(LUNES);

        assertThat(jornada.workingDay()).isTrue();
        assertThat(jornada.departureAt()).isEqualTo(OffsetDateTime.parse("2027-01-04T09:00-05:00"));
        assertThat(jornada.returnLimitAt())
                .isEqualTo(OffsetDateTime.parse("2027-01-04T17:00-05:00"));
        assertThat(jornada.deliveryMinutes()).isEqualTo(480);
    }

    @Test
    void laPausaRestaTiempoDeReparto() {
        var horario = horario(60, 60, 30, dia(DayOfWeek.MONDAY, "08:00", "18:00"));

        assertThat(horario.para(LUNES).deliveryMinutes()).isEqualTo(450);
    }

    @Test
    void unDiaSinHorarioNoEsLaborable() {
        WorkdayHours sabado = WorkSchedule.inicial().para(LUNES.plusDays(5));

        assertThat(sabado.workingDay()).isFalse();
        assertThat(sabado.departureAt()).isNull();
        assertThat(sabado.returnLimitAt()).isNull();
        assertThat(sabado.deliveryMinutes()).isZero();
    }

    @Test
    void elSabadoDeMedioDiaTieneSusPropiasHoras() {
        var horario =
                horario(
                        60,
                        30,
                        null,
                        dia(DayOfWeek.SATURDAY, "08:00", "12:00"),
                        dia(DayOfWeek.MONDAY, "08:00", "18:00"));

        WorkdayHours sabado = horario.para(LUNES.plusDays(5));

        assertThat(sabado.returnLimitAt())
                .isEqualTo(OffsetDateTime.parse("2027-01-09T11:30-05:00"));
        assertThat(sabado.deliveryMinutes()).isEqualTo(150);
        assertThat(horario.days())
                .extracting(WorkSchedule.Day::dayOfWeek)
                .containsExactly(DayOfWeek.MONDAY, DayOfWeek.SATURDAY);
    }

    @Test
    void informaTodosLosCamposMalosALaVez() {
        var error =
                catchThrowableOfType(
                        ValidacionMultipleException.class,
                        () ->
                                horario(
                                        -1,
                                        481,
                                        241,
                                        dia(DayOfWeek.MONDAY, "18:00", "08:00"),
                                        dia(DayOfWeek.MONDAY, "08:00", "18:00")));

        assertThat(error.errores())
                .extracting(ErrorDeCampo::field)
                .containsExactly(
                        "loadMinutes",
                        "closingMarginMinutes",
                        "breakMinutes",
                        "days[0].end",
                        "days[1].dayOfWeek",
                        "days[1].end");
    }

    @Test
    void sinDiasOSinTiempoDeRepartoNoVale() {
        var sinDias =
                catchThrowableOfType(
                        ValidacionMultipleException.class, () -> horario(60, 60, null));
        var sinTiempo =
                catchThrowableOfType(
                        ValidacionMultipleException.class,
                        () -> horario(60, 60, 60, dia(DayOfWeek.SATURDAY, "08:00", "11:00")));

        assertThat(sinDias.errores()).extracting(ErrorDeCampo::field).containsExactly("days");
        assertThat(sinTiempo.errores())
                .extracting(ErrorDeCampo::field)
                .containsExactly("days[0].end");
    }

    private static WorkSchedule horario(
            int carga, int margen, Integer pausa, WorkSchedule.Day... dias) {
        return new WorkSchedule(null, List.of(dias), carga, margen, pausa, 120, 5);
    }

    private static WorkSchedule.Day dia(DayOfWeek dia, String inicio, String fin) {
        return new WorkSchedule.Day(dia, LocalTime.parse(inicio), LocalTime.parse(fin));
    }
}
