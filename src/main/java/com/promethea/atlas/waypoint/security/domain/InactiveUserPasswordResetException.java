package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Un usuario inactivo recibe su contraseña nueva al reactivarlo. Sale como 409. */
public class InactiveUserPasswordResetException extends ConflictException {
    public InactiveUserPasswordResetException() {
        super("El usuario está inactivo. Reactívalo para darle una contraseña nueva.");
    }
}
