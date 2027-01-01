package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import com.promethea.atlas.waypoint.kpi.application.EntregasAtrasadas;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Las entregas en {@code DELAYED}: siguen abiertas y ya pasó su ventana. */
@Component
public class EntregasAtrasadasAdapter implements EntregasAtrasadas {

    private final DatabaseClient db;

    public EntregasAtrasadasAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<Long> contar() {
        return db.sql("SELECT count(*) AS n FROM delivery WHERE status = 'DELAYED'")
                .mapValue(Long.class)
                .one();
    }
}
