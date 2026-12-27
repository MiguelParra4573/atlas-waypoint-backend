package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.data.repository.reactive.ReactiveSortingRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface VehicleRepository
        extends ReactiveCrudRepository<VehicleRow, UUID>,
                ReactiveSortingRepository<VehicleRow, UUID> {

    Mono<VehicleRow> findByPlate(String plate);

    Mono<Boolean> existsByPlate(String plate);

    Flux<VehicleRow> findByStatus(VehicleStatus status);

    Flux<VehicleRow> findByStatusNotOrderByPlate(VehicleStatus status);

    /**
     * Página de vehículos por placa. Sin {@code status} es la flota operativa (todo menos
     * retirados, el denominador del KPI de utilización); con {@code status} es exactamente ese
     * estado. {@code q} es un trozo de placa en mayúsculas. El tope de 200 por página se repite
     * aquí aunque {@code PageParams} ya lo aplique, para que ninguna otra llamada pueda saltárselo
     * (G-WPT-012).
     */
    @Query(
            """
            SELECT * FROM vehicle
            WHERE ((CAST(:status AS varchar) IS NULL AND status <> 'DECOMMISSIONED')
                   OR status = CAST(:status AS varchar))
              AND (CAST(:q AS varchar) IS NULL OR strpos(plate, CAST(:q AS varchar)) > 0)
            ORDER BY plate LIMIT LEAST(:size, 200) OFFSET :offset
            """)
    Flux<VehicleRow> findFiltrados(
            @Nullable String status, @Nullable String q, int size, long offset);

    @Query(
            """
            SELECT count(*) FROM vehicle
            WHERE ((CAST(:status AS varchar) IS NULL AND status <> 'DECOMMISSIONED')
                   OR status = CAST(:status AS varchar))
              AND (CAST(:q AS varchar) IS NULL OR strpos(plate, CAST(:q AS varchar)) > 0)
            """)
    Mono<Long> countFiltrados(@Nullable String status, @Nullable String q);

    @Query(
            """
            SELECT v.* FROM vehicle v
            JOIN vehicle_geofence vg ON vg.vehicle_id = v.id
            WHERE vg.geofence_id = :geofenceId
            ORDER BY v.plate LIMIT LEAST(:size, 200) OFFSET :offset
            """)
    Flux<VehicleRow> findAsignadosAGeocerca(UUID geofenceId, int size, long offset);

    @Query("SELECT count(*) FROM vehicle_geofence WHERE geofence_id = :geofenceId")
    Mono<Long> countAsignadosAGeocerca(UUID geofenceId);

    Mono<Boolean> existsByTypeAndStatusNot(String type, VehicleStatus status);

    Mono<Boolean> existsByPlateAndIdNot(String plate, UUID id);

    /** UPDATE condicional: escribe solo si el vehículo sigue en {@code esperado}. */
    @Modifying
    @Query(
            "UPDATE vehicle SET status = :nuevo, updated_at = now() WHERE id = :id AND status ="
                    + " :esperado")
    Mono<Integer> actualizarEstadoSiEstaba(UUID id, String esperado, String nuevo);

    /** Devuelve el id solo si no está de baja; la fila queda bloqueada contra cambios. */
    @Query("SELECT id FROM vehicle WHERE id = :id AND status <> 'DECOMMISSIONED' FOR SHARE")
    Mono<UUID> bloquearOperativo(UUID id);
}
