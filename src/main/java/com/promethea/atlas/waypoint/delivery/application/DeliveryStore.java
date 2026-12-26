package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface DeliveryStore {

    Mono<Delivery> guardar(Delivery delivery);

    Mono<Delivery> buscarPorId(UUID id);

    /** Todas las entregas, de la más reciente a la más antigua; {@code estado} nulo no filtra. */
    Flux<Delivery> listar(@Nullable DeliveryStatus estado, PageParams pagina);

    Mono<Long> contar(@Nullable DeliveryStatus estado);

    Flux<Delivery> pendientes(PageParams pagina);

    Mono<Long> contarPendientes();

    Flux<Delivery> delVehiculo(UUID vehicleId);

    Flux<Delivery> activasDelVehiculo(UUID vehicleId);

    /**
     * Anota cuándo el vehículo estuvo por primera vez en el origen, con un UPDATE condicional: solo
     * si la entrega sigue PENDING, con ese vehículo y sin llegada anotada. Devuelve {@code false}
     * si no escribió nada.
     */
    Mono<Boolean> registrarLlegadaAlOrigen(UUID deliveryId, UUID vehicleId, OffsetDateTime llegada);

    /**
     * Guarda el nuevo estado de la entrega solo si en la base sigue en uno de {@code previos}: un
     * UPDATE condicional, para que dos transiciones simultáneas no se pisen. Devuelve {@code false}
     * si ya no estaba en ninguno de esos estados y no escribió nada.
     */
    Mono<Boolean> transicionar(Delivery nueva, Set<DeliveryStatus> previos);

    /**
     * Entregas con {@code planned_end} anterior a {@code momento} que siguen PENDING o IN_TRANSIT.
     */
    Flux<Delivery> vencidasSinEntregar(OffsetDateTime momento);
}
