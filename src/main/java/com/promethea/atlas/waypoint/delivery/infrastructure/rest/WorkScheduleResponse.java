package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public record WorkScheduleResponse(
        @Nullable UUID centerId,
        List<Dia> days,
        int loadMinutes,
        int closingMarginMinutes,
        @Nullable Integer breakMinutes,
        int noticeMinutes,
        int serviceMinutes) {

    public record Dia(int dayOfWeek, String start, String end) {}

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    static WorkScheduleResponse desde(WorkSchedule horario) {
        return new WorkScheduleResponse(
                horario.centerId(),
                horario.days().stream()
                        .map(
                                dia ->
                                        new Dia(
                                                dia.dayOfWeek().getValue(),
                                                texto(dia.start()),
                                                texto(dia.end())))
                        .toList(),
                horario.loadMinutes(),
                horario.closingMarginMinutes(),
                horario.breakMinutes(),
                horario.noticeMinutes(),
                horario.serviceMinutes());
    }

    private static String texto(LocalTime hora) {
        return HORA.format(hora);
    }
}
