package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

/** El conductor está dado de baja y no puede recibir un vehículo. */
public class DriverInactiveException extends ConflictException {
    public DriverInactiveException(UUID id) {
        super("Este conductor está inactivo y no puede recibir un vehículo.", id);
    }
}
