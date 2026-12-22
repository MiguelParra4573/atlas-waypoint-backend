package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El filtro {@code active} de un listado no es true, false ni all. */
public class InvalidActiveFilterException extends BusinessRuleException {

    public InvalidActiveFilterException(String valor) {
        super("Filtro active inválido: " + valor + ". Use true, false o all.");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("active");
    }
}
