package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import com.promethea.atlas.waypoint.kpi.application.AlertasDelRango;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import com.promethea.atlas.waypoint.kpi.domain.ResumenDeAlertas;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Una sola consulta sobre {@code alert}, por la hora en que se abrió cada una. */
@Component
public class AlertasDelRangoAdapter implements AlertasDelRango {

    private static final String SQL =
            """
            SELECT count(*) FILTER (WHERE type = 'SPEEDING') AS excesos,
                   count(*) FILTER (WHERE type = 'GEOFENCE_EXIT') AS salidas,
                   (avg(extract(epoch FROM acknowledged_at - triggered_at)) / 60)::float8 AS minutos
            FROM alert
            WHERE triggered_at >= :desde AND triggered_at < :hasta
            """;

    private final DatabaseClient db;

    public AlertasDelRangoAdapter(DatabaseClient db) {
        this.db = db;
    }

    /** {@code avg} ignora las que nadie reconoció; sin ninguna reconocida da nulo. */
    @Override
    public Mono<ResumenDeAlertas> resumen(RangoDeKpis rango) {
        return db.sql(SQL)
                .bind("desde", rango.desde())
                .bind("hasta", rango.hasta())
                .map(
                        (fila, meta) ->
                                new ResumenDeAlertas(
                                        valor(fila.get("excesos", Long.class)),
                                        valor(fila.get("salidas", Long.class)),
                                        fila.get("minutos", Double.class)))
                .one();
    }

    private static long valor(Long conteo) {
        return conteo == null ? 0 : conteo;
    }
}
