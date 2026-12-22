package com.promethea.atlas.waypoint.kpi.application;

import com.promethea.atlas.waypoint.kpi.domain.MuestraDePosicion;
import com.promethea.atlas.waypoint.kpi.domain.RangoDeKpis;
import reactor.core.publisher.Flux;

/**
 * Puerto de salida: las posiciones de toda la flota en un rango, insumo de los KPIs 2 y 3.
 *
 * <p>Con un rango largo puede ser mucho (unos 5,7 millones de filas por día con 200 vehículos). Sin
 * decidir G-WPT-043 (tope de rango) y G-WPT-008 (retención), el costo no está acotado.
 */
public interface HistorialDeMovimiento {

    /** Ordenadas por vehículo y, dentro de cada uno, por {@code ts}. Vacío si no hay telemetría. */
    Flux<MuestraDePosicion> muestras(RangoDeKpis rango);
}
