package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;

/**
 * Estado del vehículo tal como lo ve la API. Copia los valores de {@link VehicleStatus} para que el
 * contrato HTTP no dependa del dominio: si el enumerado del dominio cambia, el contrato solo cambia
 * cuando se decide aquí. La traducción hacia el dominio se hace por nombre en el controlador,
 * porque una regla de ArchUnit prohíbe que un método de la capa rest devuelva un tipo del dominio.
 */
public enum VehicleStatusDto {
    IDLE,
    ACTIVE,
    MAINTENANCE,
    DECOMMISSIONED;

    public static VehicleStatusDto desde(VehicleStatus status) {
        return valueOf(status.name());
    }
}
