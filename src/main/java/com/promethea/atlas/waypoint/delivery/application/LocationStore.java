package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface LocationStore {

    Mono<Location> guardar(Location punto);

    Mono<Location> buscarPorId(UUID id);

    /** {@code activo} nulo lista activos e inactivos. */
    Flux<Location> listar(@Nullable Boolean activo, PageParams pagina);

    Mono<Long> contar(@Nullable Boolean activo);

    Mono<Boolean> estaReferenciado(UUID id);

    Mono<Void> borrar(UUID id);
}
