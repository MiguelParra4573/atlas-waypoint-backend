package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface DistributionCenterStore {

    Mono<DistributionCenter> guardar(DistributionCenter centro);

    Mono<DistributionCenter> buscarPorId(UUID id);

    /** {@code activo} nulo lista activos e inactivos. */
    Flux<DistributionCenter> listar(@Nullable Boolean activo, PageParams pagina);

    /** Todos los activos, sin paginar. */
    Flux<DistributionCenter> activos();

    Mono<Long> contar(@Nullable Boolean activo);

    /** Si otro centro (distinto de {@code excepto}) ya usa ese nombre. */
    Mono<Boolean> existeNombre(String nombre, @Nullable UUID excepto);
}
