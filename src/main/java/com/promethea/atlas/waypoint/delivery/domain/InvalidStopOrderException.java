package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El orden pedido no trae cada parada de la jornada una sola vez. Sale como 422. */
public class InvalidStopOrderException extends BusinessRuleException {

    public InvalidStopOrderException() {
        super("El orden debe incluir todas las paradas de la ruta, una sola vez cada una.");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("stopIds");
    }
}
