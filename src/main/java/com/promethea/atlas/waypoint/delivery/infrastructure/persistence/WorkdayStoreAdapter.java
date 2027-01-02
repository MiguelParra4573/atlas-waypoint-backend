package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.application.FiltroDeJornadas;
import com.promethea.atlas.waypoint.delivery.application.PaqueteSinProgramar;
import com.promethea.atlas.waypoint.delivery.application.ResumenDeJornada;
import com.promethea.atlas.waypoint.delivery.application.WorkdayStore;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PackageCodeInUseException;
import com.promethea.atlas.waypoint.delivery.domain.PlannedHours;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayAlreadyExistsException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayChangedException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStop;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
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
                .onErrorMap(viola("uq_workday_vehicle_date"), ex -> yaTieneUna(jornada))
                .flatMap(fila -> guardarParadas(jornada, fila));
    }

    @Override
    @Transactional
    public Mono<Workday> guardarPlan(Workday jornada) {
        WorkdayRow fila =
                WorkdayRow.de(jornada, Objects.requireNonNull(jornada.origin().id(), "sin origen"));
        return jornadas.actualizarTrazoSiEstaba(
                        Objects.requireNonNull(fila.id(), "sin guardar"),
                        fila.version(),
                        fila.returnPolyline(),
                        fila.distanceM(),
                        fila.durationS(),
                        fila.plannedReturnAt())
                .filter(filas -> filas > 0)
                .switchIfEmpty(Mono.error(WorkdayChangedException::new))
                .flatMap(
                        filas ->
                                borrarLoQueNoTrae(jornada, fila.id())
                                        .then(Mono.defer(() -> guardarParadas(jornada, fila))));
    }

    /** Solo después de comprobar la versión: así, lo que falta es lo que se quitó. */
    private Mono<Void> borrarLoQueNoTrae(Workday jornada, UUID id) {
        Set<UUID> conParada =
                jornada.stops().stream().map(WorkdayStop::id).collect(Collectors.toSet());
        Set<UUID> conPaquete =
                jornada.stops().stream()
                        .flatMap(parada -> parada.packages().stream())
                        .map(WorkdayPackage::deliveryId)
                        .collect(Collectors.toSet());
        Mono<Void> susPaquetes =
                paquetes.findByWorkdayIdOrderByPackageCode(id)
                        .filter(fila -> !conPaquete.contains(fila.id()))
                        .collectList()
                        .filter(sobran -> !sobran.isEmpty())
                        .flatMap(paquetes::deleteAll);
        Mono<Void> susParadas =
                paradas.findByWorkdayIdOrderByPosition(id)
                        .filter(fila -> !conParada.contains(fila.id()))
                        .collectList()
                        .filter(sobran -> !sobran.isEmpty())
                        .flatMap(
                                sobran ->
                                        paradas.deleteAll(sobran)
                                                .then(
                                                        puntos.borrarSinUso(
                                                                sobran.stream()
                                                                        .map(
                                                                                WorkdayStopRow
                                                                                        ::locationId)
                                                                        .toList()))
                                                .then());
        return susPaquetes.then(susParadas);
    }

    /** La parada que ya tiene id se actualiza; el orden se comprueba al confirmar. */
    private Mono<Workday> guardarParadas(Workday jornada, WorkdayRow fila) {
        return Flux.fromIterable(jornada.stops())
                .index()
                .concatMap(parada -> guardar(parada.getT2(), parada.getT1().intValue() + 1, fila))
                .then(Mono.defer(() -> buscarPorId(fila.id())));
    }

    private Mono<Void> guardar(WorkdayStop parada, int position, WorkdayRow jornada) {
        return conId(parada.location())
                .flatMap(
                        ubicacion ->
                                paradas.save(
                                        WorkdayStopRow.de(
                                                parada, jornada.id(), ubicacion, position)))
                .flatMapMany(
                        fila ->
                                Flux.fromIterable(parada.packages())
                                        .filter(paquete -> paquete.deliveryId() == null)
                                        .concatMap(paquete -> insertar(paquete, jornada, fila)))
                .then();
    }

    private Mono<Void> insertar(WorkdayPackage paquete, WorkdayRow jornada, WorkdayStopRow parada) {
        PackageRow fila = PackageRow.de(paquete, jornada, parada);
        return paquetes.recuperarLibre(fila)
                .filter(recuperadas -> recuperadas > 0)
                .switchIfEmpty(Mono.defer(() -> paquetes.save(fila).thenReturn(1)))
                .onErrorMap(
                        viola("uq_delivery_package"),
                        ex -> new PackageCodeInUseException(paquete.code()))
                .then();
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
    public Flux<PaqueteSinProgramar> sinProgramar() {
        return paquetes.sinProgramar();
    }

    @Override
    public Flux<ResumenDeJornada> listar(FiltroDeJornadas filtro) {
        WorkdayStatus estado = filtro.status();
        return jornadas.listar(
                        filtro.desde(),
                        filtro.hasta(),
                        filtro.vehicleId(),
                        estado == null ? null : estado.name())
                .map(WorkdayStoreAdapter::resumen);
    }

    private static ResumenDeJornada resumen(WorkdayRepository.FilaDeLista fila) {
        return new ResumenDeJornada(
                fila.id(),
                fila.version(),
                fila.workDate(),
                fila.vehicleId(),
                fila.centerId(),
                fila.centerName(),
                fila.status(),
                new PlannedHours(
                        fila.departureAt(),
                        fila.returnLimitAt(),
                        fila.serviceMinutes(),
                        fila.breakMinutes()),
                fila.stopCount(),
                fila.packageCount(),
                fila.totalKg(),
                fila.distanceM(),
                fila.plannedReturnAt());
    }

    @Override
    public Flux<UltimoIntento> ultimosIntentos(Collection<String> codigos) {
        // Un IN vacío no es SQL válido.
        return codigos.isEmpty() ? Flux.empty() : paquetes.ultimosIntentos(codigos);
    }

    @Override
    public Flux<JornadaVigente> vigentes(Collection<UUID> vehiculos, Collection<LocalDate> fechas) {
        if (vehiculos.isEmpty() || fechas.isEmpty()) {
            return Flux.empty();
        }
        return jornadas.vigentes(vehiculos, fechas)
                .collect(Collectors.groupingBy(WorkdayRepository.ParadaVigente::id))
                .flatMapIterable(Map::values)
                .map(WorkdayStoreAdapter::vigente);
    }

    private static JornadaVigente vigente(List<WorkdayRepository.ParadaVigente> filas) {
        WorkdayRepository.ParadaVigente jornada = filas.get(0);
        List<Coordenada> paradas =
                filas.stream()
                        .filter(fila -> fila.lat() != null)
                        .map(fila -> new Coordenada(fila.lat(), fila.lon()))
                        .toList();
        return new JornadaVigente(
                jornada.id(),
                jornada.vehicleId(),
                jornada.workDate(),
                jornada.centerId(),
                jornada.centerName(),
                jornada.status(),
                Math.toIntExact(
                        filas.stream().mapToLong(WorkdayRepository.ParadaVigente::cargoKg).sum()),
                paradas);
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

    @Override
    public Mono<Boolean> cambiarVehiculo(Workday nueva) {
        return jornadas.actualizarVehiculoSiEstaba(
                        Objects.requireNonNull(nueva.id()),
                        nueva.status().name(),
                        nueva.version(),
                        nueva.vehicleId())
                .onErrorMap(viola("uq_workday_vehicle_date"), ex -> yaTieneUna(nueva))
                .map(filas -> filas > 0);
    }

    private static WorkdayAlreadyExistsException yaTieneUna(Workday jornada) {
        return new WorkdayAlreadyExistsException(jornada.vehicleId(), jornada.date());
    }

    @Override
    public Mono<Void> asignarPaquetes(UUID jornada, @Nullable UUID vehiculo) {
        return paquetes.asignar(jornada, vehiculo).then();
    }

    @Override
    public Mono<Void> soltarPaquetes(UUID jornada) {
        return paquetes.soltar(jornada).then();
    }

    private static Predicate<Throwable> viola(String restriccion) {
        return ex ->
                ex instanceof DataIntegrityViolationException
                        && String.valueOf(ex.getMessage()).contains(restriccion);
    }
}
