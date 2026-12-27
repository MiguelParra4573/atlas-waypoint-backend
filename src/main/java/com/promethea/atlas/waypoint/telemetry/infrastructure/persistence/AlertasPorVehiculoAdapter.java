package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.telemetry.application.AlertaDelVehiculo;
import com.promethea.atlas.waypoint.telemetry.application.AlertasPorVehiculo;
import com.promethea.atlas.waypoint.telemetry.application.EstadosDeAlerta;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Lee la tabla {@code alert} con SQL, para no importar alert. */
@Component
public class AlertasPorVehiculoAdapter implements AlertasPorVehiculo {

    private final DatabaseClient db;

    public AlertasPorVehiculoAdapter(DatabaseClient db) {
        this.db = db;
    }

    // El id desempata dos disparos del mismo instante: sin él la paginación podría repetir.
    private static final String SELECCION =
            """
            SELECT id, type, severity, status, triggered_at, resolved_at, rule_id,
                rule_name, measured_value, threshold_value, zone_name, lat, lon
            FROM alert
            WHERE vehicle_id = :id AND status IN (:estados)
            ORDER BY triggered_at DESC, id
            """;

    @Override
    public Flux<AlertaDelVehiculo> delVehiculo(UUID vehicleId, EstadosDeAlerta estados) {
        return leer(filtrada(SELECCION, vehicleId, estados));
    }

    @Override
    public Flux<AlertaDelVehiculo> delVehiculo(
            UUID vehicleId, EstadosDeAlerta estados, PageParams pagina) {
        return leer(
                filtrada(SELECCION + " LIMIT :size OFFSET :offset", vehicleId, estados)
                        .bind("size", pagina.size())
                        .bind("offset", pagina.desplazamiento()));
    }

    @Override
    public Mono<Long> contar(UUID vehicleId, EstadosDeAlerta estados) {
        return filtrada(
                        "SELECT count(*) FROM alert"
                                + " WHERE vehicle_id = :id AND status IN (:estados)",
                        vehicleId,
                        estados)
                .map(fila -> Objects.requireNonNull(fila.get(0, Long.class)))
                .one();
    }

    private DatabaseClient.GenericExecuteSpec filtrada(
            String sql, UUID vehicleId, EstadosDeAlerta estados) {
        return db.sql(sql).bind("id", vehicleId).bind("estados", estados.estados());
    }

    private static Flux<AlertaDelVehiculo> leer(DatabaseClient.GenericExecuteSpec consulta) {
        return consulta.map(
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
