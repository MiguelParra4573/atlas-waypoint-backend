package com.promethea.atlas.waypoint.kpi.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lo que los KPIs 2 y 3 necesitan de una fila de {@code position}. No es {@code Position} de
 * telemetry: un módulo no importa el dominio de otro.
 *
 * @param speedKmh nulo si el dispositivo no la mandó
 */
public record MuestraDePosicion(
        UUID vehicleId, OffsetDateTime ts, double lat, double lon, @Nullable Double speedKmh) {

    /** Detenida si la velocidad es conocida y menor que 1 km/h; sin velocidad no se sabe. */
    public boolean detenida() {
        return speedKmh != null && speedKmh < 1;
    }
}
