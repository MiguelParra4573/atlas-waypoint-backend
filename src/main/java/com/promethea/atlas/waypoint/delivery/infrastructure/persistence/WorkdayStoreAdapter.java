package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.application.WorkdayStore;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PackageCodeInUseException;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayAlreadyExistsException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStop;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Las jornadas en Postgres. Leer una completa son cuatro consultas, tenga las paradas que tenga:
 * jornada, paradas, paquetes y ubicaciones.
 */
@Component
public class WorkdayStoreAdapter implements WorkdayStore {

    private final WorkdayRepository jornadas;
    private final WorkdayStopRepository paradas;
    private final PackageRepository paquetes;
    private final LocationRepository puntos;

    WorkdayStoreAdapter(
            WorkdayRepository jornadas,
            WorkdayStopRepository paradas,
            PackageRepository paquetes,
            LocationRepository puntos) {
        this.jornadas = jornadas;
        this.paradas = paradas;
        this.paquetes = paquetes;
        this.puntos = puntos;
    }

    @Override
    @Transactional
    public Mono<Workday> crear(Workday jornada) {
        return conId(jornada.origin())
                .flatMap(origen -> jornadas.save(WorkdayRow.de(jornada, origen)))
                .onErrorMap(
                        viola("uq_workday_vehicle_date"),
                        ex ->
                                new WorkdayAlreadyExistsException(
                                        jornada.vehicleId(), jornada.date()))
                .flatMap(
                        fila ->
                                Flux.fromIterable(jornada.stops())
                                        .index()
                                        .concatMap(
                                                parada ->
                                                        insertar(
                                                                parada.getT2(),
                                                                parada.getT1().intValue() + 1,
                                                                fila))
                                        .then(Mono.defer(() -> buscarPorId(fila.id()))));
    }

    private Mono<Void> insertar(WorkdayStop parada, int position, WorkdayRow jornada) {
        return conId(parada.location())
                .flatMap(
                        ubicacion ->
                                paradas.save(
                                        WorkdayStopRow.de(
                                                parada, jornada.id(), ubicacion, position)))
                .flatMapMany(
                        fila ->
                                Flux.fromIterable(parada.packages())
                                        .concatMap(paquete -> insertar(paquete, jornada, fila)))
                .then();
    }

    private Mono<PackageRow> insertar(
            WorkdayPackage paquete, WorkdayRow jornada, WorkdayStopRow parada) {
        return paquetes.save(PackageRow.de(paquete, jornada, parada))
                .onErrorMap(
                        viola("uq_delivery_package"),
                        ex -> new PackageCodeInUseException(paquete.code()));
    }

    private Mono<UUID> conId(Location ubicacion) {
        return ubicacion.id() != null
                ? Mono.just(ubicacion.id())
                : puntos.save(ubicacion).map(guardada -> Objects.requireNonNull(guardada.id()));
    }

    @Override
    public Mono<Workday> buscarPorId(UUID id) {
        return jornadas.findById(id)
                .flatMap(
                        jornada ->
                                paradas.findByWorkdayIdOrderByPosition(id)
                                        .collectList()
                                        .zipWhen(filas -> paquetesPorParada(id))
                                        .flatMap(t -> armar(jornada, t.getT1(), t.getT2())));
    }

    private Mono<Map<UUID, List<WorkdayPackage>>> paquetesPorParada(UUID jornada) {
        return paquetes.findByWorkdayIdOrderByPackageCode(jornada)
                .collect(
                        Collectors.groupingBy(
                                PackageRow::workdayStopId,
                                Collectors.mapping(PackageRow::aDominio, Collectors.toList())));
    }

    private Mono<Workday> armar(
            WorkdayRow jornada,
            List<WorkdayStopRow> filas,
            Map<UUID, List<WorkdayPackage>> porParada) {
        List<UUID> ubicaciones =
                Stream.concat(
                                Stream.of(jornada.originLocationId()),
                                filas.stream().map(WorkdayStopRow::locationId))
                        .distinct()
                        .toList();
        return puntos.findAllById(ubicaciones)
                .collectMap(ubicacion -> Objects.requireNonNull(ubicacion.id()))
                .map(
                        porId ->
                                jornada.aDominio(
                                        porId.get(jornada.originLocationId()),
                                        filas.stream()
                                                .map(
                                                        parada ->
                                                                parada.aDominio(
                                                                        porId.get(
                                                                                parada
                                                                                        .locationId()),
                                                                        porParada.getOrDefault(
                                                                                parada.id(),
                                                                                List.of())))
                                                .toList()));
    }

    @Override
    public Mono<Boolean> transicionar(Workday nueva, WorkdayStatus previo) {
        return jornadas.actualizarEstadoSiEstaba(
                        Objects.requireNonNull(nueva.id()),
                        previo.name(),
                        nueva.version(),
                        nueva.status().name(),
                        nueva.departedAt(),
                        nueva.departureEstimated(),
                        nueva.closedAt())
                .map(filas -> filas > 0);
    }

    private static Predicate<Throwable> viola(String restriccion) {
        return ex ->
                ex instanceof DataIntegrityViolationException
                        && String.valueOf(ex.getMessage()).contains(restriccion);
    }
}
