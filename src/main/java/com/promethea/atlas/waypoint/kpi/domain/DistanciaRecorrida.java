package com.promethea.atlas.waypoint.kpi.domain;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * KPI 2: kilómetros recorridos por la flota, sumando la distancia haversine entre lecturas seguidas
 * del mismo vehículo. Un tramo cuya velocidad implícita supera el máximo (salto de GPS) o cuyo
 * intervalo no es positivo se descarta.
 */
public final class DistanciaRecorrida {

    /** Radio medio de la Tierra en km (IUGG). */
    static final double RADIO_TERRESTRE_KM = 6371.0088;

    private DistanciaRecorrida() {}

    /**
     * Suma los tramos válidos de cada vehículo, ordenados por {@code ts}; nunca une dos vehículos.
     *
     * @param velocidadMaximaKmh tope de velocidad implícita de un tramo, en km/h
     */
    public static double km(List<MuestraDePosicion> muestras, double velocidadMaximaKmh) {
        Map<UUID, List<MuestraDePosicion>> porVehiculo =
                muestras.stream().collect(Collectors.groupingBy(MuestraDePosicion::vehicleId));
        double total = 0;
        for (List<MuestraDePosicion> lecturas : porVehiculo.values()) {
            List<MuestraDePosicion> ordenadas = new ArrayList<>(lecturas);
            ordenadas.sort(Comparator.comparing(MuestraDePosicion::ts));
            for (int i = 0; i < ordenadas.size() - 1; i++) {
                total += tramo(ordenadas.get(i), ordenadas.get(i + 1), velocidadMaximaKmh);
            }
        }
        return total;
    }

    private static double tramo(
            MuestraDePosicion a, MuestraDePosicion b, double velocidadMaximaKmh) {
        double horas = Duration.between(a.ts(), b.ts()).toNanos() / 3_600_000_000_000.0;
        if (horas <= 0) {
            return 0;
        }
        double km = haversineKm(a.lat(), a.lon(), b.lat(), b.lon());
        return km / horas > velocidadMaximaKmh ? 0 : km;
    }

    static double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double f1 = Math.toRadians(lat1);
        double f2 = Math.toRadians(lat2);
        double df = Math.toRadians(lat2 - lat1);
        double dl = Math.toRadians(lon2 - lon1);
        double h =
                Math.sin(df / 2) * Math.sin(df / 2)
                        + Math.cos(f1) * Math.cos(f2) * Math.sin(dl / 2) * Math.sin(dl / 2);
        return 2 * RADIO_TERRESTRE_KM * Math.asin(Math.sqrt(h));
    }
}
