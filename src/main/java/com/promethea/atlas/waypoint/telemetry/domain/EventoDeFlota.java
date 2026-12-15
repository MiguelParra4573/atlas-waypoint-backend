package com.promethea.atlas.waypoint.telemetry.domain;

import java.util.Map;
import java.util.UUID;

/**
 * Un evento del stream de la flota. El {@code id} lo pone el sink al publicar, creciente, y es el
 * que el navegador devuelve en {@code Last-Event-ID}. Quien publica usa {@link #nuevo}, con id 0.
 *
 * <p>Los campos de {@code datos} dependen del tipo, y su contrato con el frontend no está decidido
 * (G-WPT-023). Mínimo de la ficha: posición con {@code ts}, {@code lat}, {@code lon} y {@code
 * speedKmh}; entrega con {@code deliveryId}, estado y hora real; alerta con {@code alertId}, {@code
 * type} y estado.
 */
public record EventoDeFlota(
        long id, TipoDeEventoDeFlota tipo, UUID vehicleId, Map<String, Object> datos) {

    public EventoDeFlota {
        datos = Map.copyOf(datos);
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
