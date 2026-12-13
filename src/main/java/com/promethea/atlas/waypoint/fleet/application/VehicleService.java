package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.DuplicatePlateException;
import com.promethea.atlas.waypoint.fleet.domain.InvalidVehicleTransitionException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleInUseException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Mono;

@Service
public class VehicleService {

    private final VehicleStore vehicleStore;
    private final OngoingDeliveries ongoingDeliveries;

    public VehicleService(VehicleStore vehicleStore, OngoingDeliveries ongoingDeliveries) {
        this.vehicleStore = vehicleStore;
        this.ongoingDeliveries = ongoingDeliveries;
    }

    public Mono<Vehicle> crear(String plate, String type, @Nullable Integer capacityKg) {
        return vehicleStore
                .existePlaca(plate)
                .flatMap(
                        exists -> {
                            if (exists) {
                                return Mono.error(() -> new DuplicatePlateException(plate));
                            } else {
                                Vehicle vehiculo = Vehicle.nuevo(plate, type, capacityKg);
                                return vehicleStore.guardar(vehiculo);
                            }
                        });
    }

    @Transactional
    public Mono<Vehicle> editar(UUID id, String type, @Nullable Integer capacityKg) {
        return vehicleStore
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new VehicleNotFoundException(id)))
                .map(v -> v.editar(type, capacityKg))
                .flatMap(vehicleStore::guardar);
    }

    @Transactional
    public Mono<Vehicle> cambiarEstado(UUID id, VehicleStatus destino) {
        return vehicleStore
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new VehicleNotFoundException(id)))
                .flatMap(
                        vehicle -> {
                            if (destino != VehicleStatus.MAINTENANCE
                                    && destino != VehicleStatus.IDLE) {
                                return Mono.error(
                                        () ->
                                                new InvalidVehicleTransitionException(
                                                        vehicle.status(), destino));
                            }
                            if (vehicle.status().exigeSinEntregasEnTransito(destino)) {
                                return ongoingDeliveries
                                        .tieneEntregasEnTransito(id)
                                        .flatMap(
                                                tiene -> {
                                                    if (tiene) {
                                                        return Mono.error(
                                                                () ->
                                                                        new VehicleInUseException(
                                                                                id.toString()));
                                                    } else {
                                                        return Mono.just(vehicle);
                                                    }
                                                });
                            } else {
                                return Mono.just(vehicle);
                            }
                        })
                .map(v -> v.cambiarEstado(destino))
                .flatMap(vehicleStore::guardar);
    }

    @Transactional
    public Mono<Vehicle> retirar(UUID id) {
        return vehicleStore
                .buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new VehicleNotFoundException(id)))
                .flatMap(
                        vehicle ->
                                ongoingDeliveries
                                        .tieneEntregasEnTransito(id)
                                        .flatMap(
                                                tiene -> {
                                                    if (tiene) {
                                                        return Mono.error(
                                                                () ->
                                                                        new VehicleInUseException(
                                                                                id.toString()));
                                                    } else {
                                                        return Mono.just(vehicle);
                                                    }
                                                }))
                .map(Vehicle::retirar)
                .flatMap(vehicleStore::guardar);
    }

    public Mono<PagedResult<Vehicle>> listar(PageParams pagina) {
        Mono<Long> totalMono = vehicleStore.contarOperativos();
        Mono<List<Vehicle>> listaMono = vehicleStore.listarOperativos(pagina).collectList();

        return Mono.zip(listaMono, totalMono)
                .map(
                        tuple ->
                                new PagedResult<>(
                                        tuple.getT1(),
                                        pagina.page(),
                                        pagina.size(),
                                        tuple.getT2()));
    }

    public Mono<VehicleAvailability> disponibilidad(UUID id) {
        return vehicleStore.buscarPorId(id).map(VehicleAvailability::desde);
    }
}
