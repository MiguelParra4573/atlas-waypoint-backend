package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El enlace no existe, venció o ya se usó. No se dice cuál: sale como 422 sobre {@code token}. */
public class InvalidAccessLinkException extends BusinessRuleException {

    public InvalidAccessLinkException() {
        super("El enlace venció o ya se usó. Pide uno nuevo.");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("token");
    }
}
