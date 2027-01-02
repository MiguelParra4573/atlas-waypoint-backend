package com.promethea.atlas.waypoint.delivery.domain;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * La jornada de un vehículo: una fecha, sus paradas en orden y los paquetes de cada una (P23, P24).
 *
 * @param id nulo antes de guardar
 * @param version sube con cada cambio guardado; quien cambia la jornada envía la que leyó
 * @param date fecha local de Quito
 * @param origin punto de partida, el del centro al planificar; con id nulo se guarda con la jornada
 * @param route nula si falta el trazo; entonces tampoco lo tienen las paradas
 * @param departureEstimated si {@code departedAt} se dedujo porque el GPS no emitió en el centro
 */
public record Workday(
        @Nullable UUID id,
        int version,
        UUID vehicleId,
        LocalDate date,
        UUID centerId,
        Location origin,
        WorkdayStatus status,
        PlannedHours hours,
        @Nullable PlannedRoute route,
        @Nullable OffsetDateTime loadedAt,
        @Nullable OffsetDateTime departedAt,
        boolean departureEstimated,
        @Nullable OffsetDateTime closedAt,
        List<WorkdayStop> stops) {

    public Workday {
        stops = List.copyOf(stops);
        boolean sinTrazo = route == null;
        if (stops.stream().anyMatch(parada -> (parada.leg() == null) != sinTrazo)) {
            throw new IllegalArgumentException("El trazo está completo o falta entero");
        }
    }

    public static Workday nueva(
            UUID vehicleId,
            LocalDate date,
            UUID centerId,
            Location origin,
            PlannedHours hours,
            @Nullable PlannedRoute route,
            List<WorkdayStop> stops) {
        return new Workday(
                null,
                0,
                vehicleId,
                date,
                centerId,
                origin,
                WorkdayStatus.DRAFT,
                hours,
                route,
                null,
                null,
                false,
                null,
                stops);
    }

    public Workday confirmada() {
        return con(WorkdayStatus.CONFIRMED, departedAt, departureEstimated, closedAt);
    }

    /** Vuelve a borrador para corregirla antes de salir. */
    public Workday reabierta() {
        return con(WorkdayStatus.DRAFT, departedAt, departureEstimated, closedAt);
    }

    public Workday cancelada() {
        return con(WorkdayStatus.CANCELLED, departedAt, departureEstimated, closedAt);
    }

    public Workday iniciada(OffsetDateTime salida, boolean estimada) {
        return con(WorkdayStatus.IN_PROGRESS, salida, estimada, closedAt);
    }

    public Workday cerrada(OffsetDateTime cierre) {
        return con(WorkdayStatus.CLOSED, departedAt, departureEstimated, cierre);
    }

    private Workday con(
            WorkdayStatus destino,
            @Nullable OffsetDateTime salida,
            boolean estimada,
            @Nullable OffsetDateTime cierre) {
        if (!status.admite(destino)) {
            throw new InvalidWorkdayTransitionException(status, destino);
        }
        return new Workday(
                id, version, vehicleId, date, centerId, origin, destino, hours, route, loadedAt,
                salida, estimada, cierre, stops);
    }
}
