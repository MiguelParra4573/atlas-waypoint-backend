package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class NoActiveAssignmentException extends ConflictException {
    public NoActiveAssignmentException(UUID driverId) {
        super("El conductor " + driverId + " no tiene vehículo vigente que liberar");
    }
}
