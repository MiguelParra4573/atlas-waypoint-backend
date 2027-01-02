package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Ya hay un paquete con ese código que no ha fallado, o ese intento ya existe: 409. */
public class PackageCodeInUseException extends ConflictException {

    public PackageCodeInUseException(String codigo) {
        super("Ya hay un paquete con el código " + codigo + ".");
    }
}
