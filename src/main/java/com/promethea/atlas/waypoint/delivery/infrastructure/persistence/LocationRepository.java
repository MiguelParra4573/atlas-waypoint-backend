package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.Location;
import java.math.BigDecimal;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface LocationRepository extends ReactiveCrudRepository<Location, UUID> {

    /**
     * Con {@code activo} nulo trae todos; el listado por defecto pide solo activos (G-WPT-028). Las
     * ubicaciones que creó un paquete no se listan nunca.
     */
    @Query(
            """
            SELECT * FROM location
            WHERE reusable AND (CAST(:activo AS boolean) IS NULL OR active = CAST(:activo AS boolean))
            ORDER BY name LIMIT :size OFFSET :offset
            """)
    Flux<Location> findPagina(@Nullable Boolean activo, int size, long offset);

    Mono<Location> findFirstByNameAndLatAndLonAndActiveTrueAndReusableTrue(
            String name, BigDecimal lat, BigDecimal lon);

    @Query(
            """
            SELECT count(*) FROM location
            WHERE reusable AND (CAST(:activo AS boolean) IS NULL OR active = CAST(:activo AS boolean))
            """)
    Mono<Long> contarPorActivo(@Nullable Boolean activo);
}
