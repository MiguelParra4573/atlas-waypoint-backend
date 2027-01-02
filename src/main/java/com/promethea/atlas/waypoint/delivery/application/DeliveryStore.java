package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import java.time.OffsetDateTime;
import java.util.Set;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida de las entregas sueltas. Ninguna lista trae los paquetes de una jornada: esos
 * van por {@link WorkdayStore}.
 */
public interface DeliveryStore {

    Mono<Delivery> guardar(Delivery delivery);

    /** También encuentra paquetes: quien cambia una entrega los rechaza. */
    Mono<Delivery> buscarPorId(UUID id);

    /** Una página de las entregas que cumplen el filtro, en el orden que este pide. */
    Flux<Delivery> listar(FiltroDeEntregas filtro, PageParams pagina);

    Mono<Long> contar(FiltroDeEntregas filtro);

    Flux<Delivery> pendientes(PageParams pagina);

    Mono<Long> contarPendientes();

    Flux<Delivery> delVehiculo(UUID vehicleId);

    Flux<Delivery> activasDelVehiculo(UUID vehicleId);

    /**
     * Si el vehículo lleva algo {@code IN_TRANSIT} o {@code DELAYED}; aquí sí cuentan los paquetes.
     */
    Mono<Boolean> tieneEnCurso(UUID vehicleId);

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
