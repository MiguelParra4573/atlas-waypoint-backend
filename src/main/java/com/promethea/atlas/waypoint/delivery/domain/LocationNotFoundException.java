package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class LocationNotFoundException extends NotFoundException {
    public LocationNotFoundException(UUID id) {
        super("Este punto de entrega no existe o fue eliminado.", id);
    }
}
