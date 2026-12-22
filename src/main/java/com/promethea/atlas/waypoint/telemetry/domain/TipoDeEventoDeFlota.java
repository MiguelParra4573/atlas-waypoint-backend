package com.promethea.atlas.waypoint.telemetry.domain;

/**
 * Las tres clases de evento que viajan por el stream de la flota (P11). {@link #nombre()} es el
 * nombre del evento SSE, el contrato con el frontend decidido en G-WPT-023.
 */
public enum TipoDeEventoDeFlota {
    /** Posición nueva de un vehículo. La publica la ingesta, P09. */
    POSICION("position"),
    /** Cambio de estado de una entrega. Lo publica T01 desde el topic deliveries.events. */
    ENTREGA("delivery"),
    /** Alerta creada o actualizada. La publica T01 desde el topic alerts.events. */
    ALERTA("alert");

    private final String nombre;

    TipoDeEventoDeFlota(String nombre) {
        this.nombre = nombre;
    }

    /** El nombre del evento SSE: el campo {@code event} que lee el navegador. */
    public String nombre() {
        return nombre;
    }
}
