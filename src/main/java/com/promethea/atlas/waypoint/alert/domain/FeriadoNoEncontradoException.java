package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class FeriadoNoEncontradoException extends NotFoundException {

    public FeriadoNoEncontradoException(UUID id) {
        super("No existe el feriado " + id);
    }
}
