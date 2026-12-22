package com.promethea.atlas.waypoint.kpi.application;

import com.promethea.atlas.waypoint.kpi.domain.CumplimientoDeEntregas;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import reactor.core.publisher.Mono;

/** Puerto de salida: el numerador y el denominador del KPI 1 en un rango. */
public interface EntregasCerradas {

    /** Siempre un valor, también con cero entregas: (0, 0). Nunca vacío. */
    Mono<CumplimientoDeEntregas> cumplimiento(RangoDeKpis rango);
}
