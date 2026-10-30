package com.promethea.atlas.waypoint.delivery.domain;

/**
 * Estado de la entrega. {@code DELAYED} no es terminal: una entrega retrasada puede acabar {@code
 * DELIVERED}, y el KPI de entregas a tiempo la cuenta igualmente como fuera de tiempo.
 */
public enum DeliveryStatus {
    PENDING,
    IN_TRANSIT,
    DELIVERED,
    DELAYED;

    public boolean terminal() {
        return this == DELIVERED;
    }

    public boolean enCurso() {
        return this == IN_TRANSIT || this == DELAYED;
    }
}
