package com.promethea.atlas.waypoint.kpi.domain;

import java.util.List;

/** KPI 2: kilómetros recorridos por la flota, sumando la distancia entre lecturas seguidas. */
public final class DistanciaRecorrida {

    private DistanciaRecorrida() {}

    /** Devuelve 0 hasta que se decida la fórmula de distancia. */
    public static double km(List<MuestraDePosicion> muestras) {
        // Sin decidir G-WPT-042: fórmula de distancia (haversine propuesta) y salto de GPS.
        return 0;
    }
}
