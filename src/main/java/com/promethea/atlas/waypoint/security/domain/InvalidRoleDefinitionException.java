package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

public class InvalidRoleDefinitionException extends BusinessRuleException {

    private final String campo;

    public InvalidRoleDefinitionException(String campo, String message) {
        super(message);
        this.campo = campo;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
