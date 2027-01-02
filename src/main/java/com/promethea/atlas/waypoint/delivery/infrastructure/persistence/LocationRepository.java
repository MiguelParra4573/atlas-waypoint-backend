package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.domain.Location;
import java.math.BigDecimal;
import java.util.Collection;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Modifying;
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

    /** Borra las que creó un paquete y ya no usa ninguna entrega ni jornada. */
    @Modifying
    @Query(
            """
            DELETE FROM location l
            WHERE l.id IN (:ids) AND NOT l.reusable
              AND NOT EXISTS (SELECT 1 FROM delivery d
                              WHERE d.origin_location_id = l.id
                                 OR d.destination_location_id = l.id)
              AND NOT EXISTS (SELECT 1 FROM workday_stop s WHERE s.location_id = l.id)
              AND NOT EXISTS (SELECT 1 FROM workday w WHERE w.origin_location_id = l.id)
            """)
    Mono<Integer> borrarSinUso(Collection<UUID> ids);

    @Query(
            """
            SELECT count(*) FROM location
            WHERE reusable AND (CAST(:activo AS boolean) IS NULL OR active = CAST(:activo AS boolean))
            """)
    Mono<Long> contarPorActivo(@Nullable Boolean activo);
}
