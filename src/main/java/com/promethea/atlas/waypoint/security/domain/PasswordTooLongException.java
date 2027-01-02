package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/**
 * BCrypt admite 72 bytes, y cada tilde o eñe ocupa dos. Sale como 422 sobre {@code newPassword}.
 */
public class PasswordTooLongException extends BusinessRuleException {

    public PasswordTooLongException() {
        super("La contraseña es demasiado larga: las tildes y las eñes ocupan el doble. Acórtala.");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("newPassword");
    }
}
