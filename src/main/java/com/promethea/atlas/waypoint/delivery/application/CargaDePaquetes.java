package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.ValidacionMultipleException;
import com.promethea.atlas.waypoint.common.ValidacionMultipleException.ErrorDeCampo;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.PlannedHours;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayChangedException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayPackage;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Guarda una lista ya revisada como jornadas en borrador, una por vehículo y día (P23, etapa 3). O
 * se guarda entera o no se guarda nada.
 */
@Service
public class CargaDePaquetes {

    private final RevisionDePaquetes revision;
    private final LocationStore puntos;
    private final WorkdayStore jornadas;
    private final PlanificadorDeJornadas planificador;
    private final TransactionalOperator transaccion;

    public CargaDePaquetes(
            RevisionDePaquetes revision,
            LocationStore puntos,
            WorkdayStore jornadas,
            PlanificadorDeJornadas planificador,
            TransactionalOperator transaccion) {
        this.revision = revision;
        this.puntos = puntos;
        this.jornadas = jornadas;
        this.planificador = planificador;
        this.transaccion = transaccion;
    }

    /**
     * Las jornadas creadas o ampliadas. Las rutas se calculan antes de abrir la transacción: el
     * motor puede tardar segundos.
     */
    public Mono<List<Workday>> guardar(UUID centerId, List<FilaPegada> pegadas) {
        return revision.revisar(centerId, pegadas)
                .doOnNext(CargaDePaquetes::exigirSinErrores)
                .flatMap(revisada -> borradores(centerId, revisada))
                .flatMapMany(planificador::planificar)
                .collectList()
                .flatMap(this::guardarTodas);
    }

    private static void exigirSinErrores(Revision revisada) {
        List<ErrorDeCampo> errores = new ArrayList<>();
        for (int i = 0; i < revisada.filas().size(); i++) {
            Revision.Fila fila = revisada.filas().get(i);
            String prefijo = "rows[" + i + "].";
            fila.errores()
                    .forEach(e -> errores.add(new ErrorDeCampo(prefijo + e.field(), e.message())));
            if (fila.estado() == Revision.Estado.UNRESOLVED) {
                errores.add(
                        new ErrorDeCampo(
                                prefijo + "address",
                                "Ubica la dirección en el mapa antes de guardar."));
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionMultipleException(errores);
        }
    }

    private Mono<List<Workday>> borradores(UUID centerId, Revision revisada) {
        return origen(revisada.centro())
                .flatMapMany(
                        origen ->
                                Flux.fromIterable(revisada.cargas())
                                        .concatMap(
                                                dia ->
                                                        borrador(centerId, origen, revisada, dia)
                                                                .map(
                                                                        borrador ->
                                                                                sumar(
                                                                                        borrador,
                                                                                        revisada))))
                .collectList();
    }

    /** El punto del centro si alguien lo guardó, con su radio; si no, uno propio de la jornada. */
    private Mono<Location> origen(DistributionCenter centro) {
        return puntos.buscarActivoPorCoordenadas(centro.name(), centro.lat(), centro.lon())
                .defaultIfEmpty(
                        Location.dePaquete(
                                centro.name(),
                                centro.lat(),
                                centro.lon(),
                                LocationService.RADIO_POR_DEFECTO));
    }

    /** El que ya tiene el vehículo ese día, con las horas con que se planificó, o uno nuevo. */
    private Mono<Workday> borrador(
            UUID centerId, Location origen, Revision revisada, Revision.CargaDelDia dia) {
        UUID existente = dia.existingWorkdayId();
        if (existente != null) {
            return jornadas.buscarPorId(existente);
        }
        return Mono.fromCallable(
                () ->
                        Workday.nueva(
                                dia.vehicleId(),
                                dia.date(),
                                centerId,
                                origen,
                                PlannedHours.de(revisada.horario(), dia.date()),
                                null,
                                List.of()));
    }

    private static Workday sumar(Workday borrador, Revision revisada) {
        Workday jornada = borrador;
        for (Revision.Fila fila : revisada.filas()) {
            Revision.Paquete paquete = Objects.requireNonNull(fila.paquete());
            Revision.Punto punto = Objects.requireNonNull(fila.ubicacion());
            if (paquete.vehicleId().equals(jornada.vehicleId())
                    && paquete.date().equals(jornada.date())) {
                jornada =
                        jornada.conPaquete(
                                Location.dePaquete(
                                        paquete.address(),
                                        punto.lat(),
                                        punto.lon(),
                                        LocationService.RADIO_POR_DEFECTO),
                                WorkdayPackage.nuevo(
                                        paquete.code(),
                                        1,
                                        paquete.recipient(),
                                        paquete.cargoKg(),
                                        paquete.windowStart(),
                                        paquete.windowEnd()));
            }
        }
        return jornada;
    }

    /**
     * Siempre en el mismo orden: dos listas a la vez con los mismos vehículos se esperan, en vez de
     * bloquearse entre sí. Si aun así se bloquean, la que pierde recibe un conflicto.
     */
    private Mono<List<Workday>> guardarTodas(List<Workday> planificadas) {
        List<Workday> enOrden =
                planificadas.stream()
                        .sorted(
                                Comparator.comparing(Workday::date)
                                        .thenComparing(Workday::vehicleId))
                        .toList();
        return Flux.fromIterable(enOrden)
                .concatMap(
                        jornada ->
                                jornada.id() == null
                                        ? jornadas.crear(jornada)
                                        : jornadas.guardarPlan(jornada))
                .collectList()
                .as(transaccion::transactional)
                .onErrorMap(ConcurrencyFailureException.class, e -> new WorkdayChangedException());
    }
}
