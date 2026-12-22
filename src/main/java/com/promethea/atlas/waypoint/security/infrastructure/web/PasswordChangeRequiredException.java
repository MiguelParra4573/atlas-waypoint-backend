package com.promethea.atlas.waypoint.security.infrastructure.web;

import org.springframework.security.access.AccessDeniedException;

/** El token lleva la marca de cambio de contraseña obligatorio y la ruta no es de las exentas. */
public class PasswordChangeRequiredException extends AccessDeniedException {

    public PasswordChangeRequiredException() {
        super("Cambio de contraseña obligatorio");
    }
}
