package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.delivery.domain.CargoExceedsCapacityException;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotAssignableException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryVehicleNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.InvalidDeliveryLocationException;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.VehicleNotAvailableException;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

@Service
public class DeliveryService {

    private final DeliveryStore entregas;
    private final LocationStore puntos;
    private final FleetVehicles vehiculos;

    public DeliveryService(DeliveryStore entregas, LocationStore puntos, FleetVehicles vehiculos) {
        this.entregas = entregas;
        this.puntos = puntos;
        this.vehiculos = vehiculos;
    }

    public Mono<Delivery> crear(
            UUID origen, UUID destino, OffsetDateTime inicio, OffsetDateTime fin, int cargaKg) {
        return Mono.fromCallable(
                        () -> Delivery.nueva(origen, destino, inicio, fin).conCarga(cargaKg))
                .flatMap(
                        entrega ->
                                Mono.when(
                                                existe(origen, "originLocationId"),
                                                existe(destino, "destinationLocationId"))
                                        .then(Mono.defer(() -> entregas.guardar(entrega))));
    }

    private Mono<Void> existe(UUID id, String campo) {
        return puntos.buscarPorId(id)
                .filter(Location::active)
                .switchIfEmpty(Mono.error(() -> new InvalidDeliveryLocationException(campo, id)))
                .then();
    }

    public Mono<Delivery> asignar(UUID deliveryId, UUID vehicleId) {
        return entregas.buscarPorId(deliveryId)
                .switchIfEmpty(Mono.error(() -> new DeliveryNotFoundException(deliveryId)))
                .flatMap(
                        entrega -> {
                            if (!entrega.admiteAsignacion()) {
                                return Mono.error(
                                        () ->
                                                new DeliveryNotAssignableException(
                                                        deliveryId, entrega.status()));
                            }
                            if (vehicleId.equals(entrega.vehicleId())) {
                                return Mono.just(entrega);
                            }
                            return vehiculos
                                    .buscar(vehicleId)
                                    .switchIfEmpty(
                                            Mono.error(
                                                    () ->
                                                            new DeliveryVehicleNotFoundException(
                                                                    vehicleId)))
                                    .flatMap(
                                            vehicle -> {
                                                if (!vehicle.recibeEntregas()) {
                                                    return Mono.error(
                                                            () ->
                                                                    new VehicleNotAvailableException(
                                                                            vehicleId));
                                                }
                                                Integer cargaKg = entrega.cargoKg();
                                                Integer capacidad = vehicle.capacityKg();
                                                if (cargaKg != null
                                                        && capacidad != null
                                                        && cargaKg > capacidad) {
                                                    return Mono.error(
                                                            () ->
                                                                    new CargoExceedsCapacityException(
                                                                            cargaKg, capacidad));
                                                }
                                                return entregas.guardar(
                                                        entrega.asignadaA(vehicleId));
                                            });
                        });
    }

    public Mono<PagedResult<Delivery>> listar(@Nullable DeliveryStatus estado, PageParams pagina) {
        return Mono.zip(
                entregas.listar(estado, pagina).collectList(),
                entregas.contar(estado),
                (items, n) -> new PagedResult<>(items, pagina.page(), pagina.size(), n));
    }

    public Mono<PagedResult<Delivery>> pendientes(PageParams pagina) {
        var lista = entregas.pendientes(pagina);
        var total = entregas.contarPendientes();
        return Mono.zip(
                lista.collectList(),
                total,
                (items, n) -> new PagedResult<>(items, pagina.page(), pagina.size(), n));
    }

    public Mono<VehicleDeliveries> delVehiculo(UUID vehicleId) {
        var lista = entregas.delVehiculo(vehicleId);
        var activas = entregas.activasDelVehiculo(vehicleId);
        return Mono.zip(lista.collectList(), activas.collectList(), VehicleDeliveries::new);
    }
}
