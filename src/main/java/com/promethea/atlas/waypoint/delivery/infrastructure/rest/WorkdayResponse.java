package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.JornadaDetallada;
import com.promethea.atlas.waypoint.delivery.domain.FailureReason;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PlannedLeg;
import com.promethea.atlas.waypoint.delivery.domain.PlannedRoute;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStop;
import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

/**
 * Una jornada completa.
 *
 * @param driverName quien conduce el vehículo ahora; nulo si no tiene conductor
 * @param center coordenadas del punto de partida con que se planificó
 * @param loadOrder ids de las paradas en el orden de carga: lo último que se entrega entra primero
 */
public record WorkdayResponse(
        UUID id,
        int version,
        LocalDate date,
        Vehicle vehicle,
        @Nullable String driverName,
        Center center,
        String status,
        OffsetDateTime departureAt,
        OffsetDateTime returnLimitAt,
        Route route,
        int totalKg,
        @Nullable OffsetDateTime loadedAt,
        @Nullable OffsetDateTime departedAt,
        boolean departureEstimated,
        @Nullable OffsetDateTime closedAt,
        List<String> issues,
        List<UUID> loadOrder,
        List<Stop> stops) {

    public record Vehicle(UUID id, String plate, @Nullable Integer capacityKg) {

        static Vehicle desde(VehiculoConConductor vehiculo) {
            return new Vehicle(vehiculo.id(), vehiculo.plate(), vehiculo.capacityKg());
        }
    }

    public record Center(UUID id, String name, BigDecimal lat, BigDecimal lon) {}

    /** Sin trazo ({@code MISSING}) todo es nulo y {@code overtimeMinutes} es 0. */
    public record Route(
            String status,
            @Nullable Integer distanceM,
            @Nullable Integer durationS,
            @Nullable OffsetDateTime plannedReturnAt,
            int overtimeMinutes,
            @Nullable String returnPolyline) {}

    /**
     * Una parada, en el orden previsto.
     *
     * @param letter A, B... Z, AA, según ese orden
     * @param visitOrder en qué lugar se visitó de verdad, desde 1; nulo si aún no se llega
     */
    public record Stop(
            UUID id,
            String letter,
            String address,
            BigDecimal lat,
            BigDecimal lon,
            int radiusM,
            @Nullable OffsetDateTime plannedArrivalAt,
            @Nullable OffsetDateTime arrivedAt,
            @Nullable OffsetDateTime departedAt,
            @Nullable Integer visitOrder,
            @Nullable String legPolyline,
            List<Parcel> packages) {}

    /** Un paquete de la parada. */
    public record Parcel(
            UUID deliveryId,
            String code,
            int attempt,
            String recipient,
            int cargoKg,
            OffsetDateTime windowStart,
            OffsetDateTime windowEnd,
            String status,
            @Nullable String failureReason,
            boolean loaded) {

        static Parcel desde(WorkdayPackage paquete) {
            FailureReason motivo = paquete.failureReason();
            return new Parcel(
                    paquete.deliveryId(),
                    paquete.code(),
                    paquete.attempt(),
                    paquete.recipient(),
                    paquete.cargoKg(),
                    paquete.windowStart(),
                    paquete.windowEnd(),
                    paquete.status().name(),
                    motivo == null ? null : motivo.name(),
                    paquete.loaded());
        }
    }

    static WorkdayResponse desde(JornadaDetallada detalle) {
        Workday jornada = detalle.jornada();
        Location origen = jornada.origin();
        List<WorkdayStop> paradas = jornada.stops();
        return new WorkdayResponse(
                jornada.id(),
                jornada.version(),
                jornada.date(),
                Vehicle.desde(detalle.vehiculo()),
                detalle.vehiculo().driverName(),
                new Center(jornada.centerId(), detalle.centerName(), origen.lat(), origen.lon()),
                jornada.status().name(),
                jornada.hours().departureAt(),
                jornada.hours().returnLimitAt(),
                route(jornada),
                jornada.totalKg(),
                jornada.loadedAt(),
                jornada.departedAt(),
                jornada.departureEstimated(),
                jornada.closedAt(),
                detalle.problemas().stream().map(Enum::name).toList(),
                ordenDeCarga(paradas),
                IntStream.range(0, paradas.size()).mapToObj(i -> stop(i, paradas)).toList());
    }

    static String estadoDelTrazo(boolean conTrazo) {
        return conTrazo ? "READY" : "MISSING";
    }

    private static Route route(Workday jornada) {
        PlannedRoute ruta = jornada.route();
        String estado = estadoDelTrazo(ruta != null);
        return ruta == null
                ? new Route(estado, null, null, null, 0, null)
                : new Route(
                        estado,
                        ruta.distanceM(),
                        ruta.durationS(),
                        ruta.plannedReturnAt(),
                        jornada.overtimeMinutes(),
                        ruta.returnPolyline());
    }

    private static List<UUID> ordenDeCarga(List<WorkdayStop> paradas) {
        List<UUID> ids = paradas.stream().map(WorkdayStop::id).collect(Collectors.toList());
        Collections.reverse(ids);
        return ids;
    }

    private static Stop stop(int i, List<WorkdayStop> paradas) {
        WorkdayStop parada = paradas.get(i);
        Location lugar = parada.location();
        PlannedLeg tramo = parada.leg();
        return new Stop(
                parada.id(),
                letra(i),
                lugar.name(),
                lugar.lat(),
                lugar.lon(),
                lugar.radiusM(),
                tramo == null ? null : tramo.plannedArrivalAt(),
                parada.arrivedAt(),
                parada.departedAt(),
                lugarEnLaVisita(parada, paradas),
                tramo == null ? null : tramo.polyline(),
                parada.packages().stream().map(Parcel::desde).toList());
    }

    private static @Nullable Integer lugarEnLaVisita(WorkdayStop parada, List<WorkdayStop> todas) {
        OffsetDateTime llegada = parada.arrivedAt();
        if (llegada == null) {
            return null;
        }
        long antes =
                todas.stream()
                        .filter(p -> p.arrivedAt() != null && p.arrivedAt().isBefore(llegada))
                        .count();
        return Math.toIntExact(antes + 1);
    }

    /** 0 es A, 25 es Z y 26 es AA. */
    static String letra(int posicion) {
        String ultima = String.valueOf((char) ('A' + posicion % 26));
        return posicion < 26 ? ultima : letra(posicion / 26 - 1) + ultima;
    }
}
