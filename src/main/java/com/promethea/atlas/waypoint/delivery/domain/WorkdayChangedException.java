package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Otro cambio se guardó entre que se leyó la jornada y se quiso guardar: 409. */
public class WorkdayChangedException extends ConflictException {

    public WorkdayChangedException() {
        super("La jornada cambió mientras tanto. Vuelve a cargarla y repite el cambio.");
    }
}
