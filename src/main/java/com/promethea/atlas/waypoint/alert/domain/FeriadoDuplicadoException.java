package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.time.LocalDate;

public class FeriadoDuplicadoException extends ConflictException {

    public FeriadoDuplicadoException(LocalDate fecha) {
        super("Ya hay un feriado o suspensión el " + fecha);
    }
}
