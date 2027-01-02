package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import java.util.UUID;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;

@Repository
interface WorkdayStopRepository extends ReactiveCrudRepository<WorkdayStopRow, UUID> {

    Flux<WorkdayStopRow> findByWorkdayIdOrderByPosition(UUID workdayId);
}
