package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** Nadie se sube ni se baja sus propios permisos. Sale como 409. */
public class OwnRoleChangeException extends ConflictException {
    public OwnRoleChangeException() {
        super("No puedes cambiar tu propio rol. Pídelo a otra persona que gestione usuarios.");
    }
}
