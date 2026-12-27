package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/**
 * Reactivar con contraseña nueva a quien ya está activo sería restablecerla sin cerrar sus
 * sesiones. Sale como 409.
 */
public class ActiveUserReactivationException extends ConflictException {
    public ActiveUserReactivationException() {
        super("El usuario ya está activo. Para darle otra contraseña, restablécela.");
    }
}
