package com.promethea.atlas.waypoint.kpi.application;

import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import com.promethea.atlas.waypoint.kpi.domain.ResumenDeAlertas;
import reactor.core.publisher.Mono;

/** Puerto de salida: los indicadores que salen de las alertas abiertas en un rango. */
public interface AlertasDelRango {

    /** Siempre un valor, también sin alertas. */
    Mono<ResumenDeAlertas> resumen(RangoDeKpis rango);
}
