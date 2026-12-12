package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class LocationInUseException extends ConflictException {
    public LocationInUseException(UUID id) {
        super(
                "No se puede borrar el punto "
                        + id
                        + " porque alguna entrega lo usa como origen o destino. Desactívelo en su"
                        + " lugar.");
    }
}
