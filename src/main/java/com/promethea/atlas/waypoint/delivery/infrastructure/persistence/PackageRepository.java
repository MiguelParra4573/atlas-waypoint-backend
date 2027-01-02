package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

/**
 * Los paquetes de las jornadas. Solo se busca por jornada: el resto de {@code delivery} no lo es.
 */
@Repository
interface PackageRepository extends ReactiveCrudRepository<PackageRow, UUID> {

    Flux<PackageRow> findByWorkdayIdOrderByPackageCode(UUID workdayId);
}
