package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Se quiso quitar el único paquete de una jornada, que se quedaría vacía: 409. */
public class LastPackageException extends ConflictException {

    public LastPackageException() {
        super("Es el único paquete de la ruta. Si ya no va a salir, cancela la ruta.");
    }
}
