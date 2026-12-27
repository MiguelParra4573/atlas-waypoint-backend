package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

/**
 * El cambio dejaría el sistema sin ningún usuario activo con {@link Permission#GESTIONAR_USUARIOS}:
 * nadie podría volver a gestionar usuarios sin SQL directo (G-WPT-047). Sale como 409.
 */
public class LastUserManagerException extends ConflictException {
    public LastUserManagerException() {
        super(
                "No se puede hacer este cambio porque no quedaría ningún usuario activo que"
                        + " gestione usuarios.");
    }
}
