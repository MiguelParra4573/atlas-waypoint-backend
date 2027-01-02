package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Mono;

@Repository
interface WorkdayRepository extends ReactiveCrudRepository<WorkdayRow, UUID> {

    /**
     * Devuelve las filas afectadas: 0 si la jornada ya no está en {@code previo} y {@code version}.
     */
    @Modifying
    @Query(
            """
            UPDATE workday
            SET status = :estado,
                departed_at = :salida,
                departure_estimated = :estimada,
                closed_at = :cierre,
                version = version + 1,
                updated_at = now()
            WHERE id = :id AND status = :previo AND version = :version
            """)
    Mono<Integer> actualizarEstadoSiEstaba(
            UUID id,
            String previo,
            int version,
            String estado,
            @Nullable OffsetDateTime salida,
            boolean estimada,
            @Nullable OffsetDateTime cierre);
}
