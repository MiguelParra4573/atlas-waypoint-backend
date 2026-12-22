package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import java.time.OffsetDateTime;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface DeliveryStore {

    Mono<Delivery> guardar(Delivery delivery);

    Mono<Delivery> buscarPorId(UUID id);

    Flux<Delivery> pendientes(PageParams pagina);

    Mono<Long> contarPendientes();

    Flux<Delivery> delVehiculo(UUID vehicleId);

    Flux<Delivery> activasDelVehiculo(UUID vehicleId);

    /**
     * Entregas con {@code planned_end} anterior a {@code momento} que siguen PENDING o IN_TRANSIT.
     */
    Flux<Delivery> vencidasSinEntregar(OffsetDateTime momento);
}
