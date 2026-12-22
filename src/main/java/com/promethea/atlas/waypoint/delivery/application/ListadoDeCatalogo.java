package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import java.util.function.BiFunction;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Arma la página de un catálogo a partir de su consulta de filas y de su conteo. */
final class ListadoDeCatalogo {

    private ListadoDeCatalogo() {}

    static <T> Mono<PagedResult<T>> pagina(
            @Nullable Boolean activo,
            PageParams pagina,
            BiFunction<@Nullable Boolean, PageParams, Flux<T>> filas,
            Function<@Nullable Boolean, Mono<Long>> conteo) {
        return Mono.zip(
                filas.apply(activo, pagina).collectList(),
                conteo.apply(activo),
                (items, total) -> new PagedResult<>(items, pagina.page(), pagina.size(), total));
    }
}
