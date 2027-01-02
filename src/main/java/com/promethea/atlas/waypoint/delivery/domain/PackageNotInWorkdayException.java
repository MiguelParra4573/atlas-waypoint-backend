package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.NotFoundException;
import java.util.UUID;

public class PackageNotInWorkdayException extends NotFoundException {

    public PackageNotInWorkdayException(UUID deliveryId) {
        super("Este paquete no está en la ruta.", deliveryId);
    }
}
