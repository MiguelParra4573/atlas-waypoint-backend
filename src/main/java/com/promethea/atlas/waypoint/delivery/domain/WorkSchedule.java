package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ValidacionMultipleException;
import com.promethea.atlas.waypoint.common.ValidacionMultipleException.ErrorDeCampo;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * Horario de trabajo de la empresa (P23, G-WPT-064). Con {@code centerId} nulo es el general; con
 * centro, la excepción de ese centro. Un día que no está en {@code days} no es laborable.
 *
 * <p>Un día empieza y termina en la misma fecha, y la carga, el margen de cierre y la pausa tienen
 * que dejar tiempo de reparto.
 */
public record WorkSchedule(
        @Nullable UUID centerId,
        List<Day> days,
        int loadMinutes,
        int closingMarginMinutes,
        @Nullable Integer breakMinutes,
        int noticeMinutes,
        int serviceMinutes) {

    /** Un día laborable: hora de entrada y de salida. */
    public record Day(DayOfWeek dayOfWeek, LocalTime start, LocalTime end) {}

    private static final int MAX_CARGA = 480;
    private static final int MAX_MARGEN = 480;
    private static final int MAX_PAUSA = 240;
    private static final int MAX_AVISO = 1440;
    private static final int MAX_ATENCION = 240;
    private static final int DIAS_DE_BUSQUEDA = 14;

    public WorkSchedule {
        List<ErrorDeCampo> errores = new ArrayList<>();
        revisarMinutos(errores, "loadMinutes", loadMinutes, MAX_CARGA);
        revisarMinutos(errores, "closingMarginMinutes", closingMarginMinutes, MAX_MARGEN);
        if (breakMinutes != null) {
            revisarMinutos(errores, "breakMinutes", breakMinutes, MAX_PAUSA);
        }
        revisarMinutos(errores, "noticeMinutes", noticeMinutes, MAX_AVISO);
        revisarMinutos(errores, "serviceMinutes", serviceMinutes, MAX_ATENCION);
        if (days.isEmpty()) {
            errores.add(new ErrorDeCampo("days", "marca al menos un día laborable"));
        }
        long fueraDeRuta =
                (long) loadMinutes
                        + closingMarginMinutes
                        + (breakMinutes == null ? 0 : breakMinutes);
        Set<DayOfWeek> vistos = EnumSet.noneOf(DayOfWeek.class);
        for (int i = 0; i < days.size(); i++) {
            Day dia = days.get(i);
            if (!vistos.add(dia.dayOfWeek())) {
                errores.add(new ErrorDeCampo("days[" + i + "].dayOfWeek", "el día está repetido"));
            }
            if (!dia.end().isAfter(dia.start())) {
                errores.add(
                        new ErrorDeCampo(
                                "days[" + i + "].end",
                                "la salida debe ser posterior a la entrada el mismo día"));
            } else if (Duration.between(dia.start(), dia.end()).toMinutes() <= fueraDeRuta) {
                errores.add(
                        new ErrorDeCampo(
                                "days[" + i + "].end",
                                "la carga, el margen y la pausa no dejan tiempo de reparto"));
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionMultipleException(errores);
        }
        days = days.stream().sorted(Comparator.comparing(Day::dayOfWeek)).toList();
    }

    /** El horario con el que arranca una empresa, mientras no lo cambie. */
    public static WorkSchedule inicial() {
        List<Day> lunesAViernes =
                Arrays.stream(DayOfWeek.values())
                        .filter(dia -> dia.getValue() <= DayOfWeek.FRIDAY.getValue())
                        .map(dia -> new Day(dia, LocalTime.of(8, 0), LocalTime.of(18, 0)))
                        .toList();
        return new WorkSchedule(null, lunesAViernes, 60, 60, null, 120, 5);
    }

    /** La entrada y la salida de esa fecha; vacío si no es laborable. */
    public Optional<Day> dia(LocalDate fecha) {
        return days.stream().filter(dia -> dia.dayOfWeek() == fecha.getDayOfWeek()).findFirst();
    }

    /**
     * El día laborable que toca planificar si el aviso está abierto en ese instante: desde {@code
     * noticeMinutes} antes de la salida del laborable anterior hasta la hora de entrada, sin
     * incluirla. Vacío fuera de ese tramo, o si no hay día laborable en los próximos 14 días.
     */
    public Optional<LocalDate> fechaAvisada(Instant ahora, Set<LocalDate> feriados) {
        LocalDate hoy = LocalDate.ofInstant(ahora, DeliveryWindowTemplate.ZONA);
        return hoy.datesUntil(hoy.plusDays(DIAS_DE_BUSQUEDA + 1L))
                .filter(fecha -> laborable(fecha, feriados))
                .filter(fecha -> ahora.isBefore(entrada(fecha)))
                .findFirst()
                .filter(siguiente -> abierto(ahora, siguiente, feriados));
    }

    /** Sin un laborable en los 14 días previos, el aviso lleva abierto desde antes. */
    private boolean abierto(Instant ahora, LocalDate siguiente, Set<LocalDate> feriados) {
        return Stream.iterate(siguiente.minusDays(1), fecha -> fecha.minusDays(1))
                .limit(DIAS_DE_BUSQUEDA)
                .filter(fecha -> laborable(fecha, feriados))
                .findFirst()
                .map(anterior -> !ahora.isBefore(inicioDelAviso(anterior)))
                .orElse(true);
    }

    private boolean laborable(LocalDate fecha, Set<LocalDate> feriados) {
        return !feriados.contains(fecha) && dia(fecha).isPresent();
    }

    private Instant entrada(LocalDate fecha) {
        return enZona(fecha, dia(fecha).orElseThrow().start()).toInstant();
    }

    private Instant inicioDelAviso(LocalDate fecha) {
        return enZona(fecha, dia(fecha).orElseThrow().end())
                .minusMinutes(noticeMinutes)
                .toInstant();
    }

    /**
     * Las horas de la jornada en una fecha local. El vehículo sale al terminar la carga y regresa
     * antes del fin de la jornada: el margen de cierre se descuenta antes del cierre.
     */
    public WorkdayHours para(LocalDate fecha) {
        return dia(fecha)
                .map(dia -> jornada(fecha, dia))
                .orElseGet(() -> new WorkdayHours(fecha, false, null, null, 0));
    }

    private WorkdayHours jornada(LocalDate fecha, Day dia) {
        OffsetDateTime salida = enZona(fecha, dia.start()).plusMinutes(loadMinutes);
        OffsetDateTime regreso = enZona(fecha, dia.end()).minusMinutes(closingMarginMinutes);
        long disponibles =
                Duration.between(salida, regreso).toMinutes()
                        - (breakMinutes == null ? 0 : breakMinutes);
        return new WorkdayHours(fecha, true, salida, regreso, Math.toIntExact(disponibles));
    }

    private static OffsetDateTime enZona(LocalDate fecha, LocalTime hora) {
        return fecha.atTime(hora).atZone(DeliveryWindowTemplate.ZONA).toOffsetDateTime();
    }

    private static void revisarMinutos(
            List<ErrorDeCampo> errores, String campo, int minutos, int maximo) {
        if (minutos < 0 || minutos > maximo) {
            errores.add(new ErrorDeCampo(campo, "debe estar entre 0 y " + maximo + " minutos"));
        }
    }
}
