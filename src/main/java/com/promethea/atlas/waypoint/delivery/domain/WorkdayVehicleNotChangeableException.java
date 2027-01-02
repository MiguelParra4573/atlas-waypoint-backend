package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Se quiso cambiar el vehículo de una jornada que ya salió o se canceló: 409. */
public class WorkdayVehicleNotChangeableException extends ConflictException {

    public WorkdayVehicleNotChangeableException(WorkdayStatus estado) {
        super(
                "La ruta está "
                        + NombresDeEstado.de(estado)
                        + ": ya no se puede cambiar su vehículo.");
    }
}
