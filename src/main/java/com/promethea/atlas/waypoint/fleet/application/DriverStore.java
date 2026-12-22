package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface DriverStore {

    Mono<Driver> guardar(Driver conductor);

    Mono<Driver> buscarPorId(UUID id);

    Mono<Boolean> existeDocumento(String document);

    Mono<Boolean> existeDocumentoDeOtro(String document, UUID id);

    /** Página de conductores; {@code active} nulo no filtra. */
    Flux<Driver> listar(PageParams pagina, @Nullable Boolean active);

    Mono<Long> contar(@Nullable Boolean active);
}
