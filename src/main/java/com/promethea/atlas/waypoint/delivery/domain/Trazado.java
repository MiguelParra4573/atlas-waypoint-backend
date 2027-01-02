package com.promethea.atlas.waypoint.delivery.domain;

import java.util.List;
import org.jspecify.annotations.Nullable;

/**
 * El recorrido por las calles de una jornada: sale del centro, visita las paradas y vuelve.
 *
 * @param aParadas un tramo por parada, desde el punto anterior, en el orden de visita
 * @param regreso de la última parada al centro; nulo si no hay paradas o no hay trazo
 * @param fallo nulo si hay trazo; si no, {@code aParadas} está vacía
 */
public record Trazado(List<Tramo> aParadas, @Nullable Tramo regreso, @Nullable FalloDeRuta fallo) {

    public static Trazado sinTrazo(FalloDeRuta fallo) {
        return new Trazado(List.of(), null, fallo);
    }

    /** Metros de toda la ruta, con el regreso. */
    public int metros() {
        return aParadas.stream().mapToInt(Tramo::metros).sum()
                + (regreso == null ? 0 : regreso.metros());
    }

    /** Segundos de manejo de toda la ruta, con el regreso; no incluye la atención en paradas. */
    public int segundos() {
        return aParadas.stream().mapToInt(Tramo::segundos).sum()
                + (regreso == null ? 0 : regreso.segundos());
    }
}
