package com.promethea.atlas.waypoint.kpi.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import org.jspecify.annotations.Nullable;

/**
 * El periodo sobre el que se calculan los cuatro KPIs: el mismo para todos, para que sean
 * comparables (P16, regla 1). Desde incluido, hasta excluido.
 */
public record RangoDeKpis(OffsetDateTime desde, OffsetDateTime hasta) {

    /**
     * Paso al que se redondea "ahora": la clave de caché dura 30 s, y el rango por defecto igual.
     */
    private static final long PASO_SEGUNDOS = 30;

    public RangoDeKpis {
        if (!hasta.isAfter(desde)) {
            throw new IllegalArgumentException("El rango de KPIs termina antes de empezar");
        }
    }

    /**
     * Resuelve el rango pedido (G-WPT-043). Sin {@code hasta}, es el instante actual redondeado
     * hacia arriba a 30 s, para que peticiones seguidas compartan clave de caché. Sin {@code
     * desde}, es la medianoche de {@code hasta} en la zona operativa: con ninguno de los dos, el
     * día operativo actual.
     *
     * @throws RangoInvalidoException si {@code hasta <= desde} o el rango excede el máximo
     */
    public static RangoDeKpis resolver(
            @Nullable OffsetDateTime desde,
            @Nullable OffsetDateTime hasta,
            Instant ahora,
            ZoneId zona,
            Duration maximo) {
        OffsetDateTime fin = hasta != null ? hasta : ahoraRedondeado(ahora);
        OffsetDateTime inicio =
                desde != null
                        ? desde
                        : fin.atZoneSameInstant(zona)
                                .toLocalDate()
                                .atStartOfDay(zona)
                                .toOffsetDateTime();
        if (!fin.isAfter(inicio)) {
            throw new RangoInvalidoException("La fecha final debe ser posterior a la inicial.");
        }
        if (Duration.between(inicio, fin).compareTo(maximo) > 0) {
            throw new RangoInvalidoException(
                    "Elige un rango más corto: el máximo es de " + maximo.toDays() + " días.");
        }
        return new RangoDeKpis(inicio, fin);
    }

    private static OffsetDateTime ahoraRedondeado(Instant ahora) {
        long segundos = ahora.getEpochSecond();
        long redondeado = (segundos / PASO_SEGUNDOS + 1) * PASO_SEGUNDOS;
        return Instant.ofEpochSecond(redondeado).atOffset(ZoneOffset.UTC);
    }
}
