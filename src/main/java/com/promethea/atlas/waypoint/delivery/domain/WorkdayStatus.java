package com.promethea.atlas.waypoint.delivery.domain;

/**
 * Estado de la jornada (P23). Solo se puede corregir antes de salir, volviendo a {@code DRAFT}; una
 * vez {@code IN_PROGRESS}, únicamente se cierra (G-WPT-058).
 */
public enum WorkdayStatus {
    DRAFT,
    CONFIRMED,
    IN_PROGRESS,
    CLOSED,
    CANCELLED;

    public boolean admite(WorkdayStatus destino) {
        return switch (this) {
            case DRAFT -> destino == CONFIRMED || destino == CANCELLED;
            case CONFIRMED -> destino == DRAFT || destino == CANCELLED || destino == IN_PROGRESS;
            case IN_PROGRESS -> destino == CLOSED;
            case CLOSED, CANCELLED -> false;
        };
    }
}
