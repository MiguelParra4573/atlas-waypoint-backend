package com.promethea.atlas.waypoint.telemetry.domain;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

/**
 * Los cortes de señal de un recorrido: dos lecturas seguidas separadas por más de {@link #UMBRAL}.
 * Los puntos llegan ordenados por {@code ts}.
 */
public final class CortesDeSenal {

    public static final Duration UMBRAL = Duration.ofMinutes(2);

    private CortesDeSenal() {}

    public static List<CorteDeSenal> de(List<Position> puntos) {
        List<CorteDeSenal> cortes = new ArrayList<>();
        for (int i = 1; i < puntos.size(); i++) {
            if (hayCorte(puntos.get(i - 1), puntos.get(i))) {
                cortes.add(new CorteDeSenal(puntos.get(i - 1).ts(), puntos.get(i).ts()));
            }
        }
        return cortes;
    }

    /** El recorrido partido en cada corte: dentro de un tramo la señal es continua. */
    public static List<List<Position>> tramos(List<Position> puntos) {
        List<List<Position>> tramos = new ArrayList<>();
        int inicio = 0;
        for (int i = 1; i < puntos.size(); i++) {
            if (hayCorte(puntos.get(i - 1), puntos.get(i))) {
                tramos.add(puntos.subList(inicio, i));
                inicio = i;
            }
        }
        if (!puntos.isEmpty()) {
            tramos.add(puntos.subList(inicio, puntos.size()));
        }
        return tramos;
    }

    static boolean hayCorte(Position antes, Position despues) {
        return Duration.between(antes.ts(), despues.ts()).compareTo(UMBRAL) > 0;
    }
}
