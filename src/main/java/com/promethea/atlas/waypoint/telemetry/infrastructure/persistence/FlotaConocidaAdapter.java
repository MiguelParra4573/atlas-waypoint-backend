package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.application.FlotaConocida;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

@Component
public class FlotaConocidaAdapter implements FlotaConocida {

    private final DatabaseClient db;

    public FlotaConocidaAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<Boolean> existe(UUID vehicleId) {
        return db.sql("SELECT EXISTS (SELECT 1 FROM vehicle WHERE id = :id)")
                .bind("id", vehicleId)
                .map(fila -> fila.get(0, Boolean.class))
                .one();
    }
}
