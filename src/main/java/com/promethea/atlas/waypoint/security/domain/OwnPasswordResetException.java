package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/** La propia se cambia sabiendo la actual, no restableciéndola. Sale como 409. */
public class OwnPasswordResetException extends ConflictException {
    public OwnPasswordResetException() {
        super("No puedes restablecer tu propia contraseña. Usa «Cambiar contraseña».");
    }
}
