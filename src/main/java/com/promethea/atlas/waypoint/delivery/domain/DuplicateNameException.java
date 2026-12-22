package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El nombre de un centro o de una plantilla ya existe: 422 con {@code field: "name"}. */
public class DuplicateNameException extends BusinessRuleException {

    public DuplicateNameException(String que, String nombre) {
        super("Ya existe " + que + " con el nombre '" + nombre + "'");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("name");
    }
}
