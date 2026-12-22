package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface DeliveryWindowTemplateRepository
        extends ReactiveCrudRepository<DeliveryWindowTemplate, UUID> {

    @Query(
            """
            SELECT * FROM delivery_window_template
            WHERE (CAST(:activo AS boolean) IS NULL OR active = CAST(:activo AS boolean))
            ORDER BY name LIMIT :size OFFSET :offset
            """)
    Flux<DeliveryWindowTemplate> findPagina(@Nullable Boolean activo, int size, long offset);

    @Query(
            """
            SELECT count(*) FROM delivery_window_template
            WHERE (CAST(:activo AS boolean) IS NULL OR active = CAST(:activo AS boolean))
            """)
    Mono<Long> contarPorActivo(@Nullable Boolean activo);

    @Query(
            """
            SELECT EXISTS (
              SELECT 1 FROM delivery_window_template
              WHERE name = :nombre
                AND (CAST(:excepto AS uuid) IS NULL OR id <> CAST(:excepto AS uuid)))
            """)
    Mono<Boolean> existeNombre(String nombre, @Nullable UUID excepto);
}
