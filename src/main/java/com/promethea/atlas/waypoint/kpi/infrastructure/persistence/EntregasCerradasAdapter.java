package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import com.promethea.atlas.waypoint.kpi.application.EntregasCerradas;
import com.promethea.atlas.waypoint.kpi.domain.CumplimientoDeEntregas;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** El KPI 1 en una sola consulta sobre {@code delivery}. */
@Component
public class EntregasCerradasAdapter implements EntregasCerradas {

    private static final String SQL =
            """
            SELECT count(*) FILTER (WHERE actual_arrival_at <= planned_end) AS a_tiempo,
                   count(*) AS cerradas
            FROM delivery
            WHERE status = 'DELIVERED'
              AND actual_arrival_at >= :desde AND actual_arrival_at < :hasta
            """;

    private final DatabaseClient db;

    public EntregasCerradasAdapter(DatabaseClient db) {
        this.db = db;
    }

    /**
     * {@code count(*)} siempre devuelve una fila, también con cero entregas. El {@code FILTER} deja
     * fuera a la que llegó tarde aunque haya pasado por {@code DELAYED}.
     */
    @Override
    public Mono<CumplimientoDeEntregas> cumplimiento(RangoDeKpis rango) {
        return db.sql(SQL)
                .bind("desde", rango.desde())
                .bind("hasta", rango.hasta())
                .map(
                        (fila, meta) ->
                                new CumplimientoDeEntregas(
                                        valor(fila.get("a_tiempo", Long.class)),
                                        valor(fila.get("cerradas", Long.class))))
                .one();
    }

    private static long valor(Long conteo) {
        return conteo == null ? 0 : conteo;
    }
}
