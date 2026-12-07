package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

public class DuplicateGeofenceNameException extends BusinessRuleException {
    public DuplicateGeofenceNameException(String name) {
        super("Ya existe una geocerca con el nombre " + name);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("name");
    }
}
