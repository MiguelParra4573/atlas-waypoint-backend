package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El filtro {@code active} del listado de puntos no es true, false ni all. */
public class InvalidLocationFilterException extends BusinessRuleException {

    public InvalidLocationFilterException(String valor) {
        super("Filtro active inválido: " + valor + ". Use true, false o all.");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("active");
    }
}
