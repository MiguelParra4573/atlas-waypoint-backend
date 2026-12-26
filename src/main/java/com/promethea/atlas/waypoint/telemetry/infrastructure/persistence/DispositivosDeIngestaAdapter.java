package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.application.DispositivoDeIngesta;
import com.promethea.atlas.waypoint.telemetry.application.DispositivosDeIngesta;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class DispositivosDeIngestaAdapter implements DispositivosDeIngesta {

    private final DatabaseClient db;

    public DispositivosDeIngestaAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<DispositivoDeIngesta> buscarPorImei(String imei) {
        return db.sql(
                        "SELECT imei, active, vehicle_id, ingest_token_hash FROM gps_device"
                                + " WHERE imei = :imei")
                .bind("imei", imei)
                .map(
                        fila ->
                                new DispositivoDeIngesta(
                                        fila.get("imei", String.class),
                                        Boolean.TRUE.equals(fila.get("active", Boolean.class)),
                                        fila.get("vehicle_id", UUID.class),
                                        fila.get("ingest_token_hash", String.class)))
                .one();
    }
}
