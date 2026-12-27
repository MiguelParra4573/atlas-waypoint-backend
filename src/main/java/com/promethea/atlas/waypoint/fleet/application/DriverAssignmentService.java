package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import com.promethea.atlas.waypoint.fleet.domain.DriverInactiveException;
import com.promethea.atlas.waypoint.fleet.domain.DriverNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.NoActiveAssignmentException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotOperationalException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

@Service
public class DriverAssignmentService {

    private final DriverStore driverStore;
    private final VehicleStore vehicleStore;
    private final DriverAssignmentStore asignaciones;
    private final Clock reloj;

    public DriverAssignmentService(
            DriverStore driverStore,
            VehicleStore vehicleStore,
            DriverAssignmentStore asignaciones,
            Clock reloj) {
        this.driverStore = driverStore;
        this.vehicleStore = vehicleStore;
        this.asignaciones = asignaciones;
        this.reloj = reloj;
    }

    @Transactional
    public Mono<DriverAssignment> asignar(
            UUID driverId, UUID vehicleId, @Nullable OffsetDateTime inicio) {

        return driverStore
                .buscarPorId(driverId)
                .switchIfEmpty(Mono.error(() -> new DriverNotFoundException(driverId)))
                .filter(Driver::active)
                .switchIfEmpty(Mono.error(() -> new DriverInactiveException(driverId)))
                .flatMap(
                        conductor ->
                                vehicleStore
                                        .buscarPorId(vehicleId)
                                        .switchIfEmpty(
                                                Mono.error(
                                                        () ->
                                                                new VehicleNotFoundException(
                                                                        vehicleId)))
                                        .flatMap(
                                                v ->
                                                        v.puedeRecibirEntregas()
                                                                ? Mono.just(v)
                                                                : Mono.error(
                                                                        () ->
                                                                                new VehicleNotOperationalException(
                                                                                        vehicleId,
                                                                                        v.plate(),
                                                                                        v
                                                                                                .status())))
                                        .flatMap(
                                                vehiculo -> {
                                                    OffsetDateTime instante =
                                                            inicio != null
                                                                    ? inicio
                                                                    : OffsetDateTime.now(reloj);
                                                    return asignaciones
                                                            .vigenteDelConductor(driverId)
                                                            .flatMap(
                                                                    asignacionVigenteConductor ->
                                                                            asignaciones.guardar(
                                                                                    asignacionVigenteConductor
                                                                                            .cerrada(
                                                                                                    instante)))
                                                            .then(
                                                                    asignaciones.vigenteDelVehiculo(
                                                                            vehicleId))
                                                            .flatMap(
                                                                    asignacionVigenteVehiculo ->
                                                                            asignaciones.guardar(
                                                                                    asignacionVigenteVehiculo
                                                                                            .cerrada(
                                                                                                    instante)))
                                                            .then(
                                                                    Mono.defer(
                                                                            () ->
                                                                                    asignaciones
                                                                                            .guardar(
                                                                                                    DriverAssignment
                                                                                                            .nueva(
                                                                                                                    driverId,
                                                                                                                    vehicleId,
                                                                                                                    instante))));
                                                }));
    }

    @Transactional
    public Mono<DriverAssignment> liberar(UUID driverId, @Nullable OffsetDateTime fin) {
        return driverStore
                .buscarPorId(driverId)
                .switchIfEmpty(Mono.error(() -> new DriverNotFoundException(driverId)))
                .flatMap(
                        conductor ->
                                asignaciones
                                        .vigenteDelConductor(driverId)
                                        .switchIfEmpty(
                                                Mono.error(
                                                        () ->
                                                                new NoActiveAssignmentException(
                                                                        driverId))))
                .flatMap(
                        asignacionVigente -> {
                            OffsetDateTime instante = fin != null ? fin : OffsetDateTime.now(reloj);
                            return asignaciones.guardar(asignacionVigente.cerrada(instante));
                        });
    }

    public Mono<DriverAssignment> actual(UUID vehicleId) {
        return asignaciones.vigenteDelVehiculo(vehicleId);
    }

    public Mono<DriverAssignment> vigenteEn(UUID vehicleId, OffsetDateTime momento) {
        return asignaciones.vigenteEn(vehicleId, momento);
    }
}
