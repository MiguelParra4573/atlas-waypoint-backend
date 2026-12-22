package com.promethea.atlas.waypoint.kpi.domain;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * KPI 3: cuánto tiempo pasó la flota casi quieta, sumando los intervalos entre lecturas. Se cuenta
 * con la telemetría y no con las alertas {@code LONG_STOP}: una parada corta no genera alerta, pero
 * sí es tiempo muerto.
 */
public final class TiempoDetenido {

    private TiempoDetenido() {}

    /**
     * Si un vehículo estaba detenido en una lectura, todo el tiempo hasta su lectura siguiente
     * cuenta como detenido. Nunca se suma entre dos vehículos distintos.
     */
    public static Duration sumar(List<MuestraDePosicion> muestras) {
        Map<UUID, List<MuestraDePosicion>> porVehiculo =
                muestras.stream().collect(Collectors.groupingBy(MuestraDePosicion::vehicleId));
        Duration total = Duration.ZERO;
        for (List<MuestraDePosicion> lecturas : porVehiculo.values()) {
            List<MuestraDePosicion> ordenadas = new ArrayList<>(lecturas);
            ordenadas.sort(Comparator.comparing(MuestraDePosicion::ts));
            for (int i = 0; i < ordenadas.size() - 1; i++) {
                if (ordenadas.get(i).detenida()) {
                    total =
                            total.plus(
                                    Duration.between(
                                            ordenadas.get(i).ts(), ordenadas.get(i + 1).ts()));
                }
            }
        }
        return total;
    }
}
