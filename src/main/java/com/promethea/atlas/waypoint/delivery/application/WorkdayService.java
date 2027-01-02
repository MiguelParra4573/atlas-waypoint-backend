package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayChangedException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayNotFoundException;
import com.promethea.atlas.waypoint.fleet.application.VehiculoConConductor;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Consulta las jornadas y reintenta el trazo de las que se quedaron sin él (P23). */
@Service
public class WorkdayService {

    private final WorkdayStore jornadas;
    private final DistributionCenterStore centros;
    private final FleetVehicles vehiculos;
    private final PlanificadorDeJornadas planificador;

    public WorkdayService(
            WorkdayStore jornadas,
            DistributionCenterStore centros,
            FleetVehicles vehiculos,
            PlanificadorDeJornadas planificador) {
        this.jornadas = jornadas;
        this.centros = centros;
        this.vehiculos = vehiculos;
        this.planificador = planificador;
    }

    /** Por fecha y placa. Son dos consultas, haya las jornadas que haya. */
    public Mono<List<JornadaEnLista>> listar(FiltroDeJornadas filtro) {
        return jornadas.listar(filtro)
                .collectList()
                .zipWhen(
                        resumenes ->
                                porId(resumenes.stream().map(ResumenDeJornada::vehicleId).toList()))
                .map(
                        t ->
                                t.getT1().stream()
                                        .map(r -> enLista(r, de(t.getT2(), r.vehicleId())))
                                        .sorted(
                                                Comparator.comparing(
                                                                (JornadaEnLista j) ->
                                                                        j.resumen().date())
                                                        .thenComparing(j -> j.vehiculo().plate()))
                                        .toList());
    }

    public Mono<JornadaDetallada> buscar(UUID id) {
        return leer(id).flatMap(this::detallar);
    }

    /**
     * Vuelve a pedir el trazo de un borrador, sin cambiar el orden de sus paradas. Si ya lo tiene,
     * o el motor sigue sin darlo, no guarda nada. Un cambio que entre mientras responde el motor
     * gana: aquí sale como conflicto.
     */
    public Mono<JornadaDetallada> trazar(UUID id, int version) {
        return leer(id, version)
                .doOnNext(Workday::exigirBorrador)
                .flatMap(
                        jornada ->
                                jornada.route() != null
                                        ? Mono.just(jornada)
                                        : planificador
                                                .trazar(jornada)
                                                .flatMap(
                                                        trazada ->
                                                                trazada.route() == null
                                                                        ? Mono.just(jornada)
                                                                        : jornadas.guardarPlan(
                                                                                trazada)))
                .flatMap(this::detallar);
    }

    /** Las jornadas, por fecha y placa, con los datos de su vehículo y su centro. */
    public Mono<List<JornadaDetallada>> detallar(List<Workday> lista) {
        Mono<Map<UUID, DistributionCenter>> susCentros =
                Flux.fromStream(() -> lista.stream().map(Workday::centerId).distinct())
                        .concatMap(centros::buscarPorId)
                        .collectMap(centro -> Objects.requireNonNull(centro.id()));
        return porId(lista.stream().map(Workday::vehicleId).toList())
                .zipWith(susCentros)
                .map(
                        t ->
                                lista.stream()
                                        .map(
                                                jornada ->
                                                        detallada(
                                                                jornada,
                                                                de(t.getT1(), jornada.vehicleId()),
                                                                de(t.getT2(), jornada.centerId())
                                                                        .name()))
                                        .sorted(
                                                Comparator.comparing(
                                                                (JornadaDetallada j) ->
                                                                        j.jornada().date())
                                                        .thenComparing(j -> j.vehiculo().plate()))
                                        .toList());
    }

    Mono<JornadaDetallada> detallar(Workday jornada) {
        return detallar(List.of(jornada)).map(lista -> lista.get(0));
    }

    private Mono<Workday> leer(UUID id) {
        return jornadas.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new WorkdayNotFoundException(id)));
    }

    /** La jornada que se va a cambiar, si sigue en la versión que leyó quien pide el cambio. */
    Mono<Workday> leer(UUID id, int version) {
        return leer(id).filter(jornada -> jornada.version() == version)
                .switchIfEmpty(Mono.error(WorkdayChangedException::new));
    }

    private Mono<Map<UUID, VehiculoConConductor>> porId(Collection<UUID> ids) {
        return vehiculos
                .conConductor(ids.stream().distinct().toList())
                .collectMap(VehiculoConConductor::id);
    }

    /** Las claves foráneas garantizan que está. */
    private static <T> T de(Map<UUID, T> porId, UUID id) {
        return Objects.requireNonNull(porId.get(id));
    }

    private static JornadaEnLista enLista(ResumenDeJornada r, VehiculoConConductor vehiculo) {
        return new JornadaEnLista(
                r,
                vehiculo,
                ProblemaDeJornada.de(
                        r.status(),
                        vehiculo,
                        r.totalKg(),
                        r.plannedReturnAt() != null,
                        r.overtimeMinutes()));
    }

    private static JornadaDetallada detallada(
            Workday jornada, VehiculoConConductor vehiculo, String centro) {
        return new JornadaDetallada(
                jornada,
                vehiculo,
                centro,
                ProblemaDeJornada.de(
                        jornada.status(),
                        vehiculo,
                        jornada.totalKg(),
                        jornada.route() != null,
                        jornada.overtimeMinutes()));
    }
}
