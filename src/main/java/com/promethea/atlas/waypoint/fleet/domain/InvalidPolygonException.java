package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

public class InvalidPolygonException extends BusinessRuleException {
    public InvalidPolygonException(String message) {
        super(message);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("polygon");
    }
}
