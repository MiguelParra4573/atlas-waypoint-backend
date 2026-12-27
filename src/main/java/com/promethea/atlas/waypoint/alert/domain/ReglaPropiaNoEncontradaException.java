package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

/** El id de la ruta no es de una regla propia: no existe o es de fábrica. */
public class ReglaPropiaNoEncontradaException extends NotFoundException {

    public ReglaPropiaNoEncontradaException(UUID id) {
        super("Esta regla no existe o fue eliminada.", id);
    }
}
