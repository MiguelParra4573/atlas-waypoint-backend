package com.promethea.atlas.waypoint.delivery.domain;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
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

    /**
     * Suma un paquete a la parada de su ubicación. Si no la hay, abre una al final y el trazo que
     * había deja de valer.
     */
    public Workday conPaquete(Location ubicacion, WorkdayPackage paquete) {
        List<WorkdayStop> nuevas = new ArrayList<>(stops);
        for (int i = 0; i < nuevas.size(); i++) {
            if (nuevas.get(i).location().mismoPunto(ubicacion)) {
                nuevas.set(i, nuevas.get(i).conPaquete(paquete));
                return conPlan(route, nuevas);
            }
        }
        nuevas.add(WorkdayStop.nueva(ubicacion, null, List.of(paquete)));
        return conParadas(nuevas);
    }

    /**
     * Quita un paquete. Si era el último de su parada, la parada también se va y el trazo que había
     * deja de valer.
     */
    public Workday sinPaquete(UUID deliveryId) {
        exigirBorrador();
        List<WorkdayStop> sinEl = stops.stream().map(p -> p.sinPaquete(deliveryId)).toList();
        if (sinEl.equals(stops)) {
            throw new PackageNotInWorkdayException(deliveryId);
        }
        List<WorkdayStop> quedan = sinEl.stream().filter(p -> !p.packages().isEmpty()).toList();
        if (quedan.isEmpty()) {
            throw new LastPackageException();
        }
        return quedan.size() == stops.size() ? conPlan(route, quedan) : conParadas(quedan);
    }

    /**
     * Las mismas paradas en otro orden, que las trae todas una vez. El trazo que había deja de
     * valer, salvo que el orden sea el que ya tenían.
     */
    public Workday enOrden(List<UUID> stopIds) {
        exigirBorrador();
        Map<UUID, WorkdayStop> porId =
                stops.stream()
                        .collect(
                                Collectors.toMap(
                                        parada -> Objects.requireNonNull(parada.id()),
                                        Function.identity()));
        if (stopIds.size() != stops.size() || !porId.keySet().equals(new HashSet<>(stopIds))) {
            throw new InvalidStopOrderException();
        }
        List<WorkdayStop> enOrden =
                stopIds.stream().map(id -> Objects.requireNonNull(porId.get(id))).toList();
        return enOrden.equals(stops) ? this : conParadas(enOrden);
    }

    /** Con esas paradas en ese orden, y sin trazo hasta calcularlo con {@link #conTrazo}. */
    public Workday conParadas(List<WorkdayStop> enOrden) {
        return conPlan(null, enOrden.stream().map(parada -> parada.conTramo(null)).toList());
    }

    /**
     * Con el trazo de sus paradas en el orden que tienen, y las horas previstas que salen de él. Si
     * el trazado no tiene regreso, porque falló o no hay paradas, queda sin trazo.
     *
     * <p>A cada parada se llega después del manejo hasta ella y de la atención en las anteriores.
     * La pausa se suma justo antes del regreso: no se sabe a qué hora la toman, y así cuenta en la
     * hora de vuelta sin retrasar la llegada prevista a ninguna parada.
     */
    public Workday conTrazo(Trazado trazado) {
        Tramo regreso = trazado.regreso();
        if (regreso == null) {
            return conParadas(stops);
        }
        if (trazado.aParadas().size() != stops.size()) {
            throw new IllegalArgumentException("El trazado no es el de estas paradas");
        }
        List<WorkdayStop> trazadas = new ArrayList<>();
        OffsetDateTime hora = hours.departureAt();
        for (int i = 0; i < stops.size(); i++) {
            Tramo tramo = trazado.aParadas().get(i);
            hora = hora.plusSeconds(tramo.segundos());
            trazadas.add(stops.get(i).conTramo(new PlannedLeg(tramo.polilinea(), hora)));
            hora = hora.plusMinutes(hours.serviceMinutes());
        }
        OffsetDateTime vuelta =
                hora.plusMinutes(hours.breakMinutes()).plusSeconds(regreso.segundos());
        int duracion = Math.toIntExact(Duration.between(hours.departureAt(), vuelta).toSeconds());
        return conPlan(
                new PlannedRoute(regreso.polilinea(), trazado.metros(), duracion, vuelta),
                trazadas);
    }

    /** Minutos que el regreso previsto se pasa de la hora límite; cero si cabe o falta el trazo. */
    public int overtimeMinutes() {
        return route == null ? 0 : hours.minutosDeExceso(route.plannedReturnAt());
    }

    public int totalKg() {
        return stops.stream()
                .flatMap(parada -> parada.packages().stream())
                .mapToInt(WorkdayPackage::cargoKg)
                .sum();
    }

    /** El plan solo se cambia en borrador (G-WPT-058). */
    public void exigirBorrador() {
        if (status != WorkdayStatus.DRAFT) {
            throw new WorkdayNotEditableException();
        }
    }

    private Workday conPlan(@Nullable PlannedRoute ruta, List<WorkdayStop> paradas) {
        exigirBorrador();
        return new Workday(
                id,
                version,
                vehicleId,
                date,
                centerId,
                origin,
                status,
                hours,
                ruta,
                loadedAt,
                departedAt,
                departureEstimated,
                closedAt,
                paradas);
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
