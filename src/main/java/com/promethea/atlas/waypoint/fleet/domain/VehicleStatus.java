package com.promethea.atlas.waypoint.fleet.domain;

/**
 * Disponibilidad operativa del vehículo. No describe su conectividad: la falta de señal es una
 * alerta ({@code NO_SIGNAL}), no un estado.
 *
 * <p>Transiciones permitidas: IDLE &lt;-&gt; ACTIVE, IDLE &lt;-&gt; MAINTENANCE, ACTIVE -&gt;
 * MAINTENANCE, y desde IDLE o MAINTENANCE a DECOMMISSIONED, que es final.
 */
public enum VehicleStatus {

    /** Operativo y sin entrega en curso. */
    IDLE,

    /** Operativo y con al menos una entrega en curso. */
    ACTIVE,

    /** Fuera de servicio temporalmente; no se le pueden asignar entregas. */
    MAINTENANCE,

    /** Retirado. La fila se conserva porque la telemetría y las alertas la referencian. */
    DECOMMISSIONED;

    public boolean puedeRecibirEntregas() {
        return this == IDLE || this == ACTIVE;
    }

    public boolean puedePasarA(VehicleStatus destino) {
        return switch (this) {
            case IDLE -> destino == ACTIVE || destino == MAINTENANCE || destino == DECOMMISSIONED;
            case ACTIVE -> destino == IDLE || destino == MAINTENANCE;
            case MAINTENANCE -> destino == IDLE || destino == DECOMMISSIONED;
            case DECOMMISSIONED -> false;
        };
    }

    public boolean terminal() {
        return this == DECOMMISSIONED;
    }

    public boolean exigeSinEntregasEnTransito(VehicleStatus destino) {
        return (this == ACTIVE && destino == MAINTENANCE) || destino == DECOMMISSIONED;
    }
}
