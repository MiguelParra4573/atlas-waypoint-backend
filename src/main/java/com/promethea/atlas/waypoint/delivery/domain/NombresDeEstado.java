package com.promethea.atlas.waypoint.delivery.domain;

/** Cómo se nombra cada estado de una entrega en un mensaje para la persona. */
final class NombresDeEstado {

    private NombresDeEstado() {}

    static String de(DeliveryStatus estado) {
        return switch (estado) {
            case PENDING -> "pendiente";
            case IN_TRANSIT -> "en tránsito";
            case DELIVERED -> "entregada";
            case DELAYED -> "retrasada";
            case NOT_DELIVERED -> "no entregada";
        };
    }

    static String de(WorkdayStatus estado) {
        return switch (estado) {
            case DRAFT -> "en borrador";
            case CONFIRMED -> "confirmada";
            case IN_PROGRESS -> "en curso";
            case CLOSED -> "cerrada";
            case CANCELLED -> "cancelada";
        };
    }
}
