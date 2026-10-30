package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Asignación de geocercas a vehículos. No es un {@code ReactiveCrudRepository} porque {@code
 * vehicle_geofence} tiene clave primaria compuesta, que Spring Data R2DBC no mapea: de ahí el SQL
 * explícito.
 *
 * <p>Un vehículo sin filas aquí no se evalúa para {@code GEOFENCE_EXIT}.
 */
@Repository
public class VehicleGeofenceRepository {

    private final DatabaseClient client;

    VehicleGeofenceRepository(DatabaseClient client) {
        this.client = client;
    }

    /** Idempotente: reasignar una geocerca ya asignada no falla ni duplica. */
    public Mono<Long> asignar(UUID vehicleId, UUID geofenceId) {
        return client.sql(
                        """
                        INSERT INTO vehicle_geofence (vehicle_id, geofence_id)
                        VALUES (:vehicleId, :geofenceId)
                        ON CONFLICT DO NOTHING
                        """)
                .bind("vehicleId", vehicleId)
                .bind("geofenceId", geofenceId)
                .fetch()
                .rowsUpdated();
    }

    public Mono<Long> desasignar(UUID vehicleId, UUID geofenceId) {
        return client.sql(
                        "DELETE FROM vehicle_geofence WHERE vehicle_id = :vehicleId AND geofence_id"
                                + " = :geofenceId")
                .bind("vehicleId", vehicleId)
                .bind("geofenceId", geofenceId)
                .fetch()
                .rowsUpdated();
    }

    public Flux<UUID> findGeofenceIdsByVehicleId(UUID vehicleId) {
        return client.sql("SELECT geofence_id FROM vehicle_geofence WHERE vehicle_id = :vehicleId")
                .bind("vehicleId", vehicleId)
                .map(row -> row.get("geofence_id", UUID.class))
                .all();
    }

    public Flux<UUID> findVehicleIdsByGeofenceId(UUID geofenceId) {
        return client.sql("SELECT vehicle_id FROM vehicle_geofence WHERE geofence_id = :geofenceId")
                .bind("geofenceId", geofenceId)
                .map(row -> row.get("vehicle_id", UUID.class))
                .all();
    }
}
