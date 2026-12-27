package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El filtro {@code active} del listado de puntos no es true, false ni all. */
public class InvalidLocationFilterException extends BusinessRuleException {

    public InvalidLocationFilterException(String valor) {
        super("El filtro de activos no es válido.", valor);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("active");
    }
}
