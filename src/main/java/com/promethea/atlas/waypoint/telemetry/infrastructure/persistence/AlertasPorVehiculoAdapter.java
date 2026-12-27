package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.application.AlertaDelVehiculo;
import com.promethea.atlas.waypoint.telemetry.application.AlertasPorVehiculo;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

/**
 * Lee la tabla {@code alert} con SQL: es la consulta de {@code
 * AlertRepository.findByVehicleIdOrderByTriggeredAtDesc}, escrita aquí para no importar alert.
 */
@Component
public class AlertasPorVehiculoAdapter implements AlertasPorVehiculo {

    private final DatabaseClient db;

    public AlertasPorVehiculoAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Flux<AlertaDelVehiculo> delVehiculo(UUID vehicleId) {
        return db.sql(
                        """
                        SELECT id, type, severity, status, triggered_at, resolved_at, rule_id,
                            rule_name, measured_value, threshold_value, zone_name, lat, lon
                        FROM alert
                        WHERE vehicle_id = :id
                        ORDER BY triggered_at DESC
                        """)
                .bind("id", vehicleId)
                .map(
                        fila ->
                                new AlertaDelVehiculo(
                                        fila.get("id", UUID.class),
                                        fila.get("type", String.class),
                                        fila.get("severity", String.class),
                                        fila.get("status", String.class),
                                        fila.get("triggered_at", OffsetDateTime.class),
                                        fila.get("resolved_at", OffsetDateTime.class),
                                        fila.get("rule_id", UUID.class),
                                        fila.get("rule_name", String.class),
                                        new AlertaDelVehiculo.Motivo(
                                                fila.get("measured_value", Double.class),
                                                fila.get("threshold_value", Double.class),
                                                fila.get("zone_name", String.class),
                                                fila.get("lat", Double.class),
                                                fila.get("lon", Double.class))))
                .all();
    }
}
