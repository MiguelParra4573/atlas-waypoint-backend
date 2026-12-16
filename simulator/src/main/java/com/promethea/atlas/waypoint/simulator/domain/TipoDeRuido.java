package com.promethea.atlas.waypoint.simulator.domain;

/**
 * Los cinco tipos de ruido de P08, una lista cerrada: cada uno existe para provocar un
 * comportamiento concreto aguas abajo.
 */
public enum TipoDeRuido {
    /** Velocidad sobre el límite en varias lecturas seguidas. Provoca {@code SPEEDING} (P14). */
    EXCESO_DE_VELOCIDAD,
    /** Velocidad cero durante varias lecturas. Provoca {@code LONG_STOP} (P14). */
    PARADA,
    /** Reenvío del mismo {@code (vehicleId, ts)}. Prueba la idempotencia de la ingesta (P09). */
    DUPLICADO,
    /** Una lectura retenida que sale después de la siguiente. Prueba G-WPT-019 en la ingesta. */
    DESORDEN,
    /** Punto normal del tramo: el caso mayoritario. */
    NINGUNO
}
