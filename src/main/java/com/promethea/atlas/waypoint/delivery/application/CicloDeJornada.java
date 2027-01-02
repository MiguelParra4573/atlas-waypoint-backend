package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.delivery.domain.InvalidWorkdayVehicleException;
import com.promethea.atlas.waypoint.delivery.domain.Workday;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayChangedException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.dao.ConcurrencyFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Mono;

/**
 * Lo que le pasa a una jornada antes de salir: se confirma, se reabre, se cancela o cambia de
 * vehículo (P23, etapas 6 y 7). Ella y sus paquetes cambian en la misma transacción. No registra
 * eventos: los paquetes siguen pendientes, y asignar una entrega suelta tampoco los registra.
 */
@Service
public class CicloDeJornada {

    private final WorkdayService consulta;
    private final WorkdayStore jornadas;
    private final FleetVehicles vehiculos;
    private final TransactionalOperator transaccion;
    private final Clock reloj;

    public CicloDeJornada(
            WorkdayService consulta,
            WorkdayStore jornadas,
            FleetVehicles vehiculos,
            TransactionalOperator transaccion,
            Clock reloj) {
        this.consulta = consulta;
        this.jornadas = jornadas;
        this.vehiculos = vehiculos;
        this.transaccion = transaccion;
        this.reloj = reloj;
    }

    /** Lista para salir: desde aquí sus paquetes son del vehículo. */
    public Mono<JornadaDetallada> confirmar(UUID id, int version) {
        return cambiar(
                id,
                version,
                borrador -> {
                    Workday confirmada = borrador.confirmada();
                    return vehiculos
                            .buscar(borrador.vehicleId())
                            .doOnNext(
                                    vehiculo ->
                                            borrador.exigirConfirmable(
                                                    hoy(),
                                                    vehiculo.recibeEntregas(),
                                                    vehiculo.capacityKg()))
                            .then(
                                    Mono.defer(
                                            () ->
                                                    exigirCambio(
                                                            jornadas.transicionar(
                                                                    confirmada,
                                                                    borrador.status()))))
                            .then(
                                    Mono.defer(
                                            () ->
                                                    jornadas.asignarPaquetes(
                                                            id, borrador.vehicleId())));
                });
    }

    /** Vuelve a borrador para corregirla; sus paquetes se quedan en ella, sin vehículo. */
    public Mono<JornadaDetallada> reabrir(UUID id, int version) {
        return cambiar(
                id,
                version,
                confirmada ->
                        exigirCambio(
                                        jornadas.transicionar(
                                                confirmada.reabierta(), confirmada.status()))
                                .then(Mono.defer(() -> jornadas.asignarPaquetes(id, null))));
    }

    /** No sale ese día: sus paquetes quedan libres, y el vehículo puede tener otra jornada. */
    public Mono<JornadaDetallada> cancelar(UUID id, int version) {
        return cambiar(
                id,
                version,
                jornada ->
                        exigirCambio(jornadas.transicionar(jornada.cancelada(), jornada.status()))
                                .then(Mono.defer(() -> jornadas.soltarPaquetes(id))));
    }

    public Mono<JornadaDetallada> cambiarVehiculo(UUID id, int version, UUID vehicleId) {
        return cambiar(
                id,
                version,
                jornada ->
                        vehiculos
                                .buscar(vehicleId)
                                .switchIfEmpty(
                                        Mono.error(
                                                () ->
                                                        new InvalidWorkdayVehicleException(
                                                                "Este vehículo no existe o fue"
                                                                        + " eliminado. Elige"
                                                                        + " otro.")))
                                .map(
                                        vehiculo ->
                                                jornada.enVehiculo(
                                                        vehicleId,
                                                        vehiculo.recibeEntregas(),
                                                        vehiculo.capacityKg()))
                                .filter(nueva -> !nueva.equals(jornada))
                                .flatMap(this::guardarVehiculo));
    }

    private Mono<Void> guardarVehiculo(Workday nueva) {
        return exigirCambio(jornadas.cambiarVehiculo(nueva))
                .then(
                        Mono.defer(
                                () ->
                                        nueva.status() == WorkdayStatus.CONFIRMED
                                                ? jornadas.asignarPaquetes(
                                                        Objects.requireNonNull(nueva.id()),
                                                        nueva.vehicleId())
                                                : Mono.empty()));
    }

    private Mono<JornadaDetallada> cambiar(
            UUID id, int version, Function<Workday, Mono<Void>> cambio) {
        return consulta.leer(id, version)
                .flatMap(cambio)
                .then(Mono.defer(() -> jornadas.buscarPorId(id)))
                .as(transaccion::transactional)
                .onErrorMap(ConcurrencyFailureException.class, e -> new WorkdayChangedException())
                .flatMap(consulta::detallar);
    }

    /**
     * Si dos piden lo mismo a la vez, la segunda espera a la primera y aquí recibe el conflicto.
     */
    private static Mono<Void> exigirCambio(Mono<Boolean> escritura) {
        return escritura
                .filter(cambio -> cambio)
                .switchIfEmpty(Mono.error(WorkdayChangedException::new))
                .then();
    }

    private LocalDate hoy() {
        return LocalDate.now(reloj.withZone(DeliveryWindowTemplate.ZONA));
    }
}
