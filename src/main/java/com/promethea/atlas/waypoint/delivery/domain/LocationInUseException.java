package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;
import java.util.UUID;

public class LocationInUseException extends ConflictException {
    public LocationInUseException(UUID id) {
        super(mensaje("Este punto"), id);
    }

    public LocationInUseException(UUID id, String nombre) {
        super(mensaje("El punto «" + nombre + "»"), id);
    }

    private static String mensaje(String punto) {
        return punto
                + " no se puede borrar porque hay entregas que lo usan como origen o destino."
                + " Puedes desactivarlo.";
    }
}
