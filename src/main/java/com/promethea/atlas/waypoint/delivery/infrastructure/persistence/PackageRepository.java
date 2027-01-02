package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.application.WorkdayStore;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

/** Los paquetes de las jornadas: las filas de {@code delivery} con jornada o con código. */
@Repository
interface PackageRepository extends ReactiveCrudRepository<PackageRow, UUID> {

    Flux<PackageRow> findByWorkdayIdOrderByPackageCode(UUID workdayId);

    @Query(
            """
            SELECT DISTINCT ON (package_code) package_code, status FROM delivery
            WHERE package_code IN (:codigos)
            ORDER BY package_code, attempt DESC
            """)
    Flux<WorkdayStore.UltimoIntento> ultimosIntentos(Collection<String> codigos);
}
