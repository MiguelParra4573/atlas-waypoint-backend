package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.repository.Modifying;
import org.springframework.data.r2dbc.repository.Query;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface GpsDeviceRepository extends ReactiveCrudRepository<GpsDevice, UUID> {

    @Query(
            """
            SELECT * FROM gps_device
            WHERE (CAST(:vehicleId AS uuid) IS NULL OR vehicle_id = :vehicleId)
              AND (CAST(:active AS boolean) IS NULL OR active = :active)
            ORDER BY imei LIMIT :size OFFSET :offset
            """)
    Flux<GpsDevice> findPagina(
            @Nullable UUID vehicleId, @Nullable Boolean active, int size, long offset);

    @Query(
            """
            SELECT count(*) FROM gps_device
            WHERE (CAST(:vehicleId AS uuid) IS NULL OR vehicle_id = :vehicleId)
              AND (CAST(:active AS boolean) IS NULL OR active = :active)
            """)
    Mono<Long> contar(@Nullable UUID vehicleId, @Nullable Boolean active);

    Mono<Boolean> existsByVehicleIdAndActiveTrueAndIdNot(UUID vehicleId, UUID id);

    @Modifying
    @Query(
            "UPDATE gps_device SET vehicle_id = NULL, updated_at = now() WHERE vehicle_id ="
                    + " :vehicleId")
    Mono<Integer> liberarDeVehiculo(UUID vehicleId);
}
