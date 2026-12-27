package com.promethea.atlas.waypoint.fleet.domain;

/** Cómo se nombra cada estado de un vehículo en un mensaje para la persona. */
final class NombresDeVehiculo {

    private NombresDeVehiculo() {}

    static String de(VehicleStatus estado) {
        return switch (estado) {
            case ACTIVE -> "Activo";
            case IDLE -> "Disponible";
            case MAINTENANCE -> "Mantenimiento";
            case DECOMMISSIONED -> "De baja";
        };
    }
}
