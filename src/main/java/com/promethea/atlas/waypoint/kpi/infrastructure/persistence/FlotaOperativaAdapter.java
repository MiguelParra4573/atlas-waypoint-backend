package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import com.promethea.atlas.waypoint.kpi.application.FlotaOperativa;
import com.promethea.atlas.waypoint.kpi.domain.UtilizacionDeFlota;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** El KPI 4 en una consulta sobre {@code vehicle}. */
@Component
public class FlotaOperativaAdapter implements FlotaOperativa {

    private static final String SQL =
            """
            SELECT count(*) FILTER (WHERE status = 'ACTIVE') AS en_uso,
                   count(*) FILTER (WHERE status <> 'DECOMMISSIONED') AS operativos
            FROM vehicle
            """;

    private final DatabaseClient db;

    public FlotaOperativaAdapter(DatabaseClient db) {
        this.db = db;
    }

    /**
     * Se cuentan vehículos, no entregas (G-WPT-016 y G-WPT-032). Un retirado no entra en el
     * denominador. Mientras P13 no ponga vehículos en {@code ACTIVE}, el KPI da 0.
     */
    @Override
    public Mono<UtilizacionDeFlota> utilizacion() {
        return db.sql(SQL)
                .map(
                        (fila, meta) ->
                                new UtilizacionDeFlota(
                                        valor(fila.get("en_uso", Long.class)),
                                        valor(fila.get("operativos", Long.class))))
                .one();
    }

    private static long valor(Long conteo) {
        return conteo == null ? 0 : conteo;
    }
}
