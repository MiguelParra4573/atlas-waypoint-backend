package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class FeriadoNoEncontradoException extends NotFoundException {

    public FeriadoNoEncontradoException(UUID id) {
        super("Este feriado no existe o fue eliminado.", id);
    }
}
