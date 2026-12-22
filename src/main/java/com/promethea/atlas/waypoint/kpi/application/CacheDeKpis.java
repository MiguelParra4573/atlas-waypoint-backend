package com.promethea.atlas.waypoint.kpi.application;

import com.promethea.atlas.waypoint.kpi.domain.Kpis;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import java.time.Duration;
import reactor.core.publisher.Mono;

/**
 * Puerto de salida: guarda los KPIs de un rango por un rato, para no recalcularlos en cada
 * petición.
 */
public interface CacheDeKpis {

    /** Los KPIs de ese rango si siguen vigentes; vacío si nunca se guardaron o ya vencieron. */
    Mono<Kpis> leer(RangoDeKpis rango);

    /** Guarda con esa vigencia; si ya había, lo reemplaza. */
    Mono<Void> guardar(Kpis kpis, Duration vigencia);
}
