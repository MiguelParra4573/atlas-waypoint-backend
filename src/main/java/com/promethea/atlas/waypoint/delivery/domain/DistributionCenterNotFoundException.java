package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class DistributionCenterNotFoundException extends NotFoundException {
    public DistributionCenterNotFoundException(UUID id) {
        super("No existe el centro de distribución con id " + id);
    }
}
