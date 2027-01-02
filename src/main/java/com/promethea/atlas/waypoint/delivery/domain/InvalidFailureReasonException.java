package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** Falta el motivo de la no entrega, o no es uno que se pueda declarar. */
public class InvalidFailureReasonException extends BusinessRuleException {

    public InvalidFailureReasonException() {
        super("Elige un motivo válido para registrar que no se entregó.");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("reason");
    }
}
