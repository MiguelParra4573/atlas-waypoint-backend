package com.promethea.atlas.waypoint.telemetry.domain;

/**
 * Las tres clases de evento que viajan por el stream de la flota (P11). Sus nombres en el contrato
 * con el frontend no están decididos: G-WPT-023.
 */
public enum TipoDeEventoDeFlota {
    /** Posición nueva de un vehículo. La publica la ingesta, P09. */
    POSICION,
    /** Cambio de estado de una entrega. Lo publica P13. */
    ENTREGA,
    /** Alerta creada o actualizada. La publican P14 y P15. */
    ALERTA
}
