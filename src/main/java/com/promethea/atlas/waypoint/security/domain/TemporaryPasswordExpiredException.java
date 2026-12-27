package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.UnauthorizedException;
import java.util.Optional;

/** La contraseña temporal era correcta pero se pasó el plazo para usarla. Sale como 401. */
public class TemporaryPasswordExpiredException extends UnauthorizedException {

    public TemporaryPasswordExpiredException() {
        super("Tu contraseña temporal venció. Pide a un administrador que la restablezca.");
    }

    @Override
    public Optional<String> codigo() {
        return Optional.of("TEMPORARY_PASSWORD_EXPIRED");
    }
}
