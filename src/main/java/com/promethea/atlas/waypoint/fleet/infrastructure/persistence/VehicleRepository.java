package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.time.LocalDate;
import java.util.Collection;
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
     * estado. {@code q} es un trozo de placa en mayúsculas y sin guiones. {@code exento} compara
     * con la exención vigente en {@code hoy}, la misma regla que {@code
     * ExencionPicoPlaca.vigenteEn}. El tope de 200 por página se repite aquí aunque {@code
     * PageParams} ya lo aplique, para que ninguna otra llamada pueda saltárselo (G-WPT-012).
     */
    @Query(
            """
            SELECT * FROM vehicle
            WHERE ((CAST(:status AS varchar) IS NULL AND status <> 'DECOMMISSIONED')
                   OR status = CAST(:status AS varchar))
              AND (CAST(:q AS varchar) IS NULL
                   OR strpos(replace(plate, '-', ''), CAST(:q AS varchar)) > 0)
              AND (CAST(:type AS varchar) IS NULL OR type = CAST(:type AS varchar))
              AND (CAST(:exento AS boolean) IS NULL
                   OR (pico_placa_exento
                       AND (pico_placa_exento_hasta IS NULL
                            OR pico_placa_exento_hasta >= CAST(:hoy AS date)))
                      = CAST(:exento AS boolean))
            ORDER BY plate LIMIT LEAST(:size, 200) OFFSET :offset
            """)
    Flux<VehicleRow> findFiltrados(
            @Nullable String status,
            @Nullable String q,
            @Nullable String type,
            @Nullable Boolean exento,
            LocalDate hoy,
            int size,
            long offset);

    @Query(
            """
            SELECT count(*) FROM vehicle
            WHERE ((CAST(:status AS varchar) IS NULL AND status <> 'DECOMMISSIONED')
                   OR status = CAST(:status AS varchar))
              AND (CAST(:q AS varchar) IS NULL
                   OR strpos(replace(plate, '-', ''), CAST(:q AS varchar)) > 0)
              AND (CAST(:type AS varchar) IS NULL OR type = CAST(:type AS varchar))
              AND (CAST(:exento AS boolean) IS NULL
                   OR (pico_placa_exento
                       AND (pico_placa_exento_hasta IS NULL
                            OR pico_placa_exento_hasta >= CAST(:hoy AS date)))
                      = CAST(:exento AS boolean))
            """)
    Mono<Long> countFiltrados(
            @Nullable String status,
            @Nullable String q,
            @Nullable String type,
            @Nullable Boolean exento,
            LocalDate hoy);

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

    /** Los operativos por placa; el nombre del tipo, dado de baja o no, o su código. */
    @Query(
            """
            SELECT v.id, v.plate, v.type, COALESCE(t.name, v.type) AS type_name, v.status,
                   v.capacity_kg
            FROM vehicle v
            LEFT JOIN vehicle_type t ON t.code = v.type
            WHERE v.status <> 'DECOMMISSIONED'
            ORDER BY v.plate
            """)
    Flux<FilaElegible> findElegibles();

    /** Proyección para elegir vehículo; no es una tabla. */
    record FilaElegible(
            UUID id,
            String plate,
            String type,
            String typeName,
            VehicleStatus status,
            @Nullable Integer capacityKg) {}

    @Query(
            """
            SELECT v.id, v.plate, v.capacity_kg, v.status, d.full_name AS driver_name
            FROM vehicle v
            LEFT JOIN driver_assignment a ON a.vehicle_id = v.id AND a.ended_at IS NULL
            LEFT JOIN driver d ON d.id = a.driver_id
            WHERE v.id IN (:ids)
            """)
    Flux<FilaConConductor> findConConductor(Collection<UUID> ids);

    /** Proyección de un vehículo con su conductor vigente; no es una tabla. */
    record FilaConConductor(
            UUID id,
            String plate,
            @Nullable Integer capacityKg,
            VehicleStatus status,
            @Nullable String driverName) {}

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
