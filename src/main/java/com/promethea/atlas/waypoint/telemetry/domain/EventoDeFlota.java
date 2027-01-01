package com.promethea.atlas.waypoint.telemetry.domain;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Un evento del stream de la flota. El {@code id} lo pone el sink al publicar, creciente, y es el
 * que el navegador devuelve en {@code Last-Event-ID}. Quien publica usa {@link #nuevo}, con id 0.
 *
 * <p>Los campos de {@code datos} dependen del tipo (contrato decidido en G-WPT-023). Mínimo de la
 * ficha: posición con {@code ts}, {@code lat}, {@code lon} y {@code speedKmh} (y {@code headingDeg}
 * si el dispositivo lo manda, y {@code speedLimitKmh} y {@code speedLimitZone} si hay límite y lo
 * pone una geocerca); entrega con {@code deliveryId}, estado y hora real; alerta con {@code
 * alertId}, {@code type} y estado.
 *
 * <p>{@code datos} admite valores nulos ({@code plate} de una alerta sin vehículo conocido, por
 * ejemplo): el contrato dice {@code |null}, no ausente. Conserva el orden de inserción.
 */
public record EventoDeFlota(
        long id, TipoDeEventoDeFlota tipo, UUID vehicleId, Map<String, Object> datos) {

    public EventoDeFlota {
        datos = Collections.unmodifiableMap(new LinkedHashMap<>(datos));
    }

    /** Un evento todavía sin id, para publicarlo. */
    public static EventoDeFlota nuevo(
            TipoDeEventoDeFlota tipo, UUID vehicleId, Map<String, Object> datos) {
        return new EventoDeFlota(0, tipo, vehicleId, datos);
    }

    /** El mismo evento con el id que le asignó el sink. */
    public EventoDeFlota conId(long nuevoId) {
        return new EventoDeFlota(nuevoId, tipo, vehicleId, datos);
    }
}
