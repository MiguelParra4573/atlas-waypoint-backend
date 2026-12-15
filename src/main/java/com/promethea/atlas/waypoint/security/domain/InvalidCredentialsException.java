package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.UnauthorizedException;

public class InvalidCredentialsException extends UnauthorizedException {

    public InvalidCredentialsException() {
        super("Correo o contraseña incorrectos");
    }
}
