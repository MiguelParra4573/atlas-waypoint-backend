package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class WorkdayNotFoundException extends NotFoundException {

    public WorkdayNotFoundException(UUID id) {
        super("Esta jornada no existe.", id);
    }
}
