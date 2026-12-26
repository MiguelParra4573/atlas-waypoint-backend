package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.application.DeliveryStore;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Component
public class DeliveryStoreAdapter implements DeliveryStore {

    private final DeliveryRepository entregas;

    public DeliveryStoreAdapter(DeliveryRepository entregas) {
        this.entregas = entregas;
    }

    @Override
    public Mono<Delivery> guardar(Delivery delivery) {
        return entregas.save(delivery);
    }

    @Override
    public Mono<Delivery> buscarPorId(UUID id) {
        return entregas.findById(id);
    }

    @Override
    public Flux<Delivery> listar(@Nullable DeliveryStatus estado, PageParams pagina) {
        return entregas.findPaginaPorEstado(
                estado == null ? null : estado.name(), pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contar(@Nullable DeliveryStatus estado) {
        return entregas.contarPorEstado(estado == null ? null : estado.name());
    }

    @Override
    public Flux<Delivery> pendientes(PageParams pagina) {
        return entregas.findSinAsignar(pagina.size(), pagina.desplazamiento());
    }

    @Override
    public Mono<Long> contarPendientes() {
        return entregas.contarSinAsignar();
    }

    @Override
    public Flux<Delivery> delVehiculo(UUID vehicleId) {
        return entregas.findByVehicleId(vehicleId);
    }

    @Override
    public Flux<Delivery> activasDelVehiculo(UUID vehicleId) {
        return entregas.findActivasPorVehiculo(vehicleId);
    }

    @Override
    public Mono<Boolean> registrarLlegadaAlOrigen(
            UUID deliveryId, UUID vehicleId, OffsetDateTime llegada) {
        return entregas.anotarLlegadaAlOrigen(deliveryId, vehicleId, llegada)
                .map(filas -> filas > 0);
    }

    @Override
    public Mono<Boolean> transicionar(Delivery nueva, Set<DeliveryStatus> previos) {
        return entregas.actualizarEstadoSiEstaba(
                        Objects.requireNonNull(nueva.id()),
                        nueva.status().name(),
                        nueva.actualDepartureAt(),
                        nueva.actualArrivalAt(),
                        previos.stream().map(DeliveryStatus::name).toList())
                .map(filas -> filas > 0);
    }

    @Override
    public Flux<Delivery> vencidasSinEntregar(OffsetDateTime momento) {
        return entregas.findVencidasSinEntregar(momento);
    }
}
