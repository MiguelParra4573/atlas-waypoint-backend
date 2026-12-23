package com.promethea.atlas.waypoint.telemetry.domain;

import java.time.Duration;
import java.time.Instant;
import org.jspecify.annotations.Nullable;

/**
 * Una posición que un dispositivo mandó por HTTP, ya en las unidades del contrato {@code
 * telemetry.raw.v1}: km/h y grados de 0 a 360 sin llegar a 360. Los protocolos de origen traen la
 * velocidad en nudos (OsmAnd, Traccar) o en m/s (Traccar Client moderno); la conversión vive aquí
 * para que haya una sola.
 *
 * @param precisionM error horizontal estimado en metros, si el dispositivo lo informa
 */
public record LecturaDeDispositivo(
        Instant ts,
        double lat,
        double lon,
        double speedKmh,
        double headingDeg,
        @Nullable Double precisionM) {

    private static final double KMH_POR_NUDO = 1.852;
    private static final double KMH_POR_MS = 3.6;

    public static double nudosAKmh(double nudos) {
        return nudos * KMH_POR_NUDO;
    }

    public static double metrosPorSegundoAKmh(double metrosPorSegundo) {
        return metrosPorSegundo * KMH_POR_MS;
    }

    /** Lleva cualquier rumbo al intervalo [0, 360). */
    public static double normalizarRumbo(double grados) {
        double resto = grados % 360;
        if (resto < 0) {
            resto += 360;
        }
        return resto >= 360 ? 0 : resto;
    }

    /**
     * Arma la lectura con las salvedades del contrato, que exige velocidad y rumbo: sin velocidad o
     * con una negativa (Android usa -1 para "desconocida") queda en 0, y sin rumbo, en 0.
     */
    public static LecturaDeDispositivo de(
            Instant ts,
            double lat,
            double lon,
            @Nullable Double speedKmh,
            @Nullable Double headingDeg,
            @Nullable Double precisionM) {
        double velocidad = speedKmh == null || !(speedKmh > 0) ? 0 : speedKmh;
        double rumbo = headingDeg == null || !Double.isFinite(headingDeg) ? 0 : headingDeg;
        return new LecturaDeDispositivo(
                ts, lat, lon, velocidad, normalizarRumbo(rumbo), precisionM);
    }

    /**
     * Descarta lo imposible: coordenadas fuera de rango o no finitas, una hora más de {@code
     * futuroMaximo} adelante de {@code ahora}, o una precisión peor que {@code precisionMaximaM}.
     * {@code ahora} entra como parámetro: el dominio no lee el reloj.
     */
    public void validar(Instant ahora, Duration futuroMaximo, double precisionMaximaM) {
        if (!Double.isFinite(lat) || lat < -90 || lat > 90) {
            throw new LecturaInvalidaException("La latitud debe estar entre -90 y 90");
        }
        if (!Double.isFinite(lon) || lon < -180 || lon > 180) {
            throw new LecturaInvalidaException("La longitud debe estar entre -180 y 180");
        }
        if (!Double.isFinite(speedKmh) || speedKmh > 1000) {
            throw new LecturaInvalidaException("La velocidad no es creíble");
        }
        if (ts.isAfter(ahora.plus(futuroMaximo))) {
            throw new LecturaInvalidaException(
                    "La hora de la lectura está más de "
                            + futuroMaximo.toMinutes()
                            + " minutos en el futuro");
        }
        if (precisionM != null && precisionM > precisionMaximaM) {
            throw new LecturaInvalidaException(
                    "La precisión ("
                            + Math.round(precisionM)
                            + " m) es peor que el máximo de "
                            + Math.round(precisionMaximaM)
                            + " m");
        }
    }
}
