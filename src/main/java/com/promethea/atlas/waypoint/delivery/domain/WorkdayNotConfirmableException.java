package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** A la jornada le falta algo para confirmarse: 409 con el motivo. */
public class WorkdayNotConfirmableException extends ConflictException {

    public WorkdayNotConfirmableException(String motivo) {
        super(motivo);
    }
}
