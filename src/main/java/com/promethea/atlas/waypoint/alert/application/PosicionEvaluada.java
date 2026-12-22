package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * La posición que la ingesta (P09) entrega al motor de reglas. Es un record de {@code application}
 * para que {@code telemetry} pueda construirlo: un módulo entra a otro solo por su {@code
 * application} (ArquitecturaTests).
 *
 * @param speedKmh nula si el dispositivo no la mandó: ninguna regla de velocidad la evalúa
 */
public record PosicionEvaluada(
        UUID vehicleId, OffsetDateTime ts, double lat, double lon, @Nullable Double speedKmh) {

    /** Casi detenido, el mismo umbral que {@code Position.detenido()}: menos de 1 km/h. */
    public boolean detenido() {
        return speedKmh != null && speedKmh < 1d;
    }

    public PuntoGeo punto() {
        return new PuntoGeo(lat, lon);
    }
}
