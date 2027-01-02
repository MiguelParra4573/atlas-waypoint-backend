package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Se quiso cambiar el plan de una jornada que ya no está en borrador: 409. */
public class WorkdayNotEditableException extends ConflictException {

    public WorkdayNotEditableException() {
        super("La jornada ya no está en borrador: no se pueden cambiar sus paradas.");
    }
}
