package com.promethea.atlas.waypoint.delivery.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.promethea.atlas.waypoint.common.ValidacionMultipleException;
import com.promethea.atlas.waypoint.common.ValidacionMultipleException.ErrorDeCampo;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

class WorkScheduleTests {

    private static final LocalDate LUNES = LocalDate.of(2027, 1, 4);

    private static final LocalDate VIERNES = LocalDate.of(2027, 1, 8);

    private static Optional<LocalDate> avisada(
            WorkSchedule horario, LocalDate fecha, String hora, LocalDate... feriados) {
        Instant ahora = OffsetDateTime.parse(fecha + "T" + hora + "-05:00").toInstant();
        return horario.fechaAvisada(ahora, Set.of(feriados));
    }

    @Test
    void elAvisoAbreAntesDeLaSalidaDelUltimoDiaLaborable() {
        var horario = WorkSchedule.inicial();

        assertThat(avisada(horario, LUNES, "15:59:59")).isEmpty();
        assertThat(avisada(horario, LUNES, "16:00:00")).contains(LUNES.plusDays(1));
    }

    @Test
    void elAvisoCierraALaHoraDeEntrada() {
        var horario = WorkSchedule.inicial();

        assertThat(avisada(horario, LUNES.plusDays(1), "07:59:59")).contains(LUNES.plusDays(1));
        assertThat(avisada(horario, LUNES.plusDays(1), "08:00:00")).isEmpty();
    }

    @Test
    void elFinDeSemanaSigueAbiertoYNombraElLunes() {
        var horario = WorkSchedule.inicial();
        LocalDate siguiente = VIERNES.plusDays(3);

        assertThat(avisada(horario, VIERNES, "16:00:00")).contains(siguiente);
        assertThat(avisada(horario, VIERNES.plusDays(1), "12:00:00")).contains(siguiente);
        assertThat(avisada(horario, VIERNES.plusDays(2), "23:59:59")).contains(siguiente);
        assertThat(avisada(horario, siguiente, "07:59:59")).contains(siguiente);
    }

    @Test
    void unLunesFeriadoPasaElAvisoAlMartes() {
        LocalDate lunesFeriado = VIERNES.plusDays(3);

        assertThat(avisada(WorkSchedule.inicial(), VIERNES, "17:00:00", lunesFeriado))
                .contains(lunesFeriado.plusDays(1));
        assertThat(avisada(WorkSchedule.inicial(), lunesFeriado, "12:00:00", lunesFeriado))
                .contains(lunesFeriado.plusDays(1));
    }

    @Test
    void unViernesFeriadoAdelantaElAvisoAlJueves() {
        LocalDate jueves = VIERNES.minusDays(1);

        assertThat(avisada(WorkSchedule.inicial(), jueves, "16:00:00", VIERNES))
                .contains(VIERNES.plusDays(3));
    }

    @Test
    void sinDiaLaborableEnCatorceDiasNoHayAviso() {
        LocalDate[] feriados = LUNES.datesUntil(LUNES.plusDays(20)).toArray(LocalDate[]::new);

        assertThat(avisada(WorkSchedule.inicial(), LUNES, "17:00:00", feriados)).isEmpty();
    }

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
