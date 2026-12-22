package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.Driver;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface DriverRepository extends ReactiveCrudRepository<Driver, UUID> {

    Mono<Driver> findByDocument(String document);

    Mono<Boolean> existsByDocument(String document);

    Mono<Boolean> existsByDocumentAndIdNot(String document, UUID id);

    @Query(
            """
            SELECT * FROM driver
            WHERE (CAST(:active AS boolean) IS NULL OR active = :active)
            ORDER BY full_name LIMIT :size OFFSET :offset
            """)
    Flux<Driver> findPagina(@Nullable Boolean active, int size, long offset);

    @Query(
            "SELECT count(*) FROM driver WHERE (CAST(:active AS boolean) IS NULL OR active ="
                    + " :active)")
    Mono<Long> contar(@Nullable Boolean active);
}
