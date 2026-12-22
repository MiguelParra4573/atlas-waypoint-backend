package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface DeliveryWindowTemplateStore {

    Mono<DeliveryWindowTemplate> guardar(DeliveryWindowTemplate plantilla);

    Mono<DeliveryWindowTemplate> buscarPorId(UUID id);

    /** {@code activo} nulo lista activos e inactivos. */
    Flux<DeliveryWindowTemplate> listar(@Nullable Boolean activo, PageParams pagina);

    Mono<Long> contar(@Nullable Boolean activo);

    /** Si otro plantilla (distinto de {@code excepto}) ya usa ese nombre. */
    Mono<Boolean> existeNombre(String nombre, @Nullable UUID excepto);
}
