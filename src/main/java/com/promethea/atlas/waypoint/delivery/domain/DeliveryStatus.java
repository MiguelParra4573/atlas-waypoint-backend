package com.promethea.atlas.waypoint.delivery.domain;

/**
 * Estado de la entrega. {@code DELAYED} no es terminal: una entrega retrasada puede acabar {@code
 * DELIVERED}, y el KPI de entregas a tiempo la cuenta igualmente como fuera de tiempo. {@code
 * NOT_DELIVERED} es terminal, lleva un {@link FailureReason} y no entra en ese KPI.
 */
public enum DeliveryStatus {
    PENDING,
    IN_TRANSIT,
    DELIVERED,
    DELAYED,
    NOT_DELIVERED;

    public boolean terminal() {
        return this == DELIVERED || this == NOT_DELIVERED;
    }

    public boolean enCurso() {
        return this == IN_TRANSIT || this == DELAYED;
    }
}
