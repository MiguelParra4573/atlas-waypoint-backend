package com.promethea.atlas.waypoint.common;

import java.util.Optional;

public abstract class BusinessRuleException extends ErrorDeNegocio {

    protected BusinessRuleException(String message) {
        super(message);
    }

    protected BusinessRuleException(String message, Object referencia) {
        super(message, referencia);
    }

    public Optional<String> campo() {
        return Optional.empty();
    }
}
