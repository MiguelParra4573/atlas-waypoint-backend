package com.promethea.atlas.waypoint.kpi.domain;

import java.time.OffsetDateTime;

/**
 * El periodo sobre el que se calculan los cuatro KPIs: el mismo para todos, para que sean
 * comparables (P16, regla 1). Desde incluido, hasta excluido.
 */
public record RangoDeKpis(OffsetDateTime desde, OffsetDateTime hasta) {

    public RangoDeKpis {
        // Sin decidir G-WPT-043: rango por defecto y largo máximo; aquí solo se exige que tenga
        // sentido.
        if (!hasta.isAfter(desde)) {
            throw new IllegalArgumentException("El rango de KPIs termina antes de empezar");
        }
    }
}
