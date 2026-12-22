package com.promethea.atlas.waypoint.kpi.application;

import com.promethea.atlas.waypoint.kpi.domain.UtilizacionDeFlota;
import reactor.core.publisher.Mono;

/** Puerto de salida: el numerador y el denominador del KPI 4. */
public interface FlotaOperativa {

    /**
     * Cuántos vehículos están en {@code ACTIVE} y cuántos no están {@code DECOMMISSIONED}, ahora.
     * Es una foto del momento, no del rango: el estado del vehículo no guarda historia.
     */
    Mono<UtilizacionDeFlota> utilizacion();
}
