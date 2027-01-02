package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.JornadaEnLista;
import com.promethea.atlas.waypoint.delivery.application.ResumenDeJornada;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Una jornada en la lista. {@code overtimeMinutes} es 0 si la ruta cabe o falta el trazo. */
public record WorkdaySummaryResponse(
        UUID id,
        int version,
        LocalDate date,
        WorkdayResponse.Vehicle vehicle,
        Center center,
        String status,
        int stopCount,
        int packageCount,
        int totalKg,
        String routeStatus,
        @Nullable Integer distanceM,
        OffsetDateTime departureAt,
        @Nullable OffsetDateTime plannedReturnAt,
        OffsetDateTime returnLimitAt,
        int overtimeMinutes,
        List<String> issues) {

    public record Center(UUID id, String name) {}

    static WorkdaySummaryResponse desde(JornadaEnLista jornada) {
        ResumenDeJornada r = jornada.resumen();
        return new WorkdaySummaryResponse(
                r.id(),
                r.version(),
                r.date(),
                WorkdayResponse.Vehicle.desde(jornada.vehiculo()),
                new Center(r.centerId(), r.centerName()),
                r.status().name(),
                r.stopCount(),
                r.packageCount(),
                r.totalKg(),
                WorkdayResponse.estadoDelTrazo(r.plannedReturnAt() != null),
                r.distanceM(),
                r.hours().departureAt(),
                r.plannedReturnAt(),
                r.hours().returnLimitAt(),
                r.overtimeMinutes(),
                jornada.problemas().stream().map(Enum::name).toList());
    }
}
