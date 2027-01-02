package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

import com.promethea.atlas.waypoint.delivery.application.PaqueteSinProgramar;
import com.promethea.atlas.waypoint.delivery.application.WorkdayStore;
import java.util.Collection;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Los paquetes de las jornadas: las filas de {@code delivery} con jornada o con código. */
@Repository
interface PackageRepository extends ReactiveCrudRepository<PackageRow, UUID> {

    Flux<PackageRow> findByWorkdayIdOrderByPackageCode(UUID workdayId);

    @Modifying
    @Query(
            """
            UPDATE delivery SET vehicle_id = :vehiculo, updated_at = now()
            WHERE workday_id = :jornada
            """)
    Mono<Integer> asignar(UUID jornada, @Nullable UUID vehiculo);

    @Modifying
    @Query(
            """
            UPDATE delivery
            SET workday_id = NULL, workday_stop_id = NULL, vehicle_id = NULL, loaded = false,
                updated_at = now()
            WHERE workday_id = :jornada
            """)
    Mono<Integer> soltar(UUID jornada);

    /**
     * El paquete que dejó libre una jornada cancelada pasa a esta parada con los datos nuevos.
     * Conserva su id, porque una alerta puede apuntarle. Devuelve 0 si no había ninguno libre.
     */
    @Modifying
    @Query(
            """
            UPDATE delivery
            SET workday_id = :#{#p.workdayId}, workday_stop_id = :#{#p.workdayStopId},
                origin_location_id = :#{#p.originLocationId},
                destination_location_id = :#{#p.destinationLocationId},
                recipient = :#{#p.recipient}, cargo_kg = :#{#p.cargoKg},
                planned_start = :#{#p.plannedStart}, planned_end = :#{#p.plannedEnd},
                updated_at = now()
            WHERE package_code = :#{#p.packageCode} AND status = 'PENDING' AND attempt = 1
              AND workday_id IS NULL AND vehicle_id IS NULL
            """)
    Mono<Integer> recuperarLibre(PackageRow p);

    @Query(
            """
            SELECT d.id AS delivery_id, d.package_code AS code, d.recipient,
                   CASE WHEN d.status = 'PENDING' THEN 'FREE' ELSE 'NOT_DELIVERED' END AS reason
            FROM delivery d
            WHERE d.package_code IS NOT NULL
              AND ((d.status = 'PENDING' AND d.workday_id IS NULL)
                OR (d.status = 'NOT_DELIVERED' AND NOT EXISTS (
                      SELECT 1 FROM delivery e
                      WHERE e.package_code = d.package_code AND e.attempt > d.attempt)))
            ORDER BY d.package_code
            """)
    Flux<PaqueteSinProgramar> sinProgramar();

    @Query(
            """
            SELECT DISTINCT ON (package_code) package_code, status,
                   (status = 'PENDING' AND attempt = 1 AND workday_id IS NULL
                     AND vehicle_id IS NULL) AS reusable
            FROM delivery
            WHERE package_code IN (:codigos)
            ORDER BY package_code, attempt DESC
            """)
    Flux<WorkdayStore.UltimoIntento> ultimosIntentos(Collection<String> codigos);
}
