package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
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

    /*
    ESQUELETO · vencidasSinEntregar   (P13)
    Firma     Flux<Delivery> vencidasSinEntregar(OffsetDateTime momento)
    Devuelve  Las entregas con planned_end anterior a momento que siguen PENDING o IN_TRANSIT.
    Terminaste Compila con la firma. Al terminar, borra este comentario.
    */
}
