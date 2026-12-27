package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El filtro {@code active} de un listado no es true, false ni all. */
public class InvalidActiveFilterException extends BusinessRuleException {

    public InvalidActiveFilterException(String valor) {
        super("El filtro de activos no es válido.", valor);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("active");
    }
}
