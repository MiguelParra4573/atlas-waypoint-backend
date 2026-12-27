package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.List;

/** Ya hay una regla propia de esa condición para uno de los tipos de vehículo; sale como 409. */
public class ReglaDeAlertaDuplicadaException extends ConflictException {

    public ReglaDeAlertaDuplicadaException(AlertType condicion, List<String> vehicleTypes) {
        super(
                "Ya existe una regla propia de "
                        + condicion
                        + " para alguno de estos tipos de vehículo: "
                        + String.join(", ", vehicleTypes));
    }
}
