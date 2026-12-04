package com.promethea.atlas.waypoint.alert.domain;

/**
 * Reconocer es humano y queda auditado; resolver es del sistema, cuando la condición deja de
 * cumplirse. Solo {@code RESOLVED} libera la deduplicación: mientras la alerta esté abierta, un
 * episodio nuevo del mismo tipo actualiza la fila en vez de crear otra.
 */
public enum AlertStatus {
    ACTIVE,
    ACKNOWLEDGED,
    RESOLVED;

    public boolean abierta() {
        return this != RESOLVED;
    }
}
