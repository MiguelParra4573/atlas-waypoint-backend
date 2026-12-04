package com.promethea.atlas.waypoint.common;

import java.util.Optional;

public abstract class BusinessRuleException extends RuntimeException {

    protected BusinessRuleException(String message) {
        super(message);
    }

    public Optional<String> campo() {
        return Optional.empty();
    }
}
