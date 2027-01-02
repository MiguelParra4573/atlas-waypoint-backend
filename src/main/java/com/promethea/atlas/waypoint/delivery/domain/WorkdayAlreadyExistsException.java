package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.time.LocalDate;
import java.util.UUID;

/** El vehículo ya tiene una jornada sin cancelar en esa fecha: 409. */
public class WorkdayAlreadyExistsException extends ConflictException {

    public WorkdayAlreadyExistsException(UUID vehicleId, LocalDate fecha) {
        super("El vehículo ya tiene una jornada para el " + fecha + ".", vehicleId);
    }
}
