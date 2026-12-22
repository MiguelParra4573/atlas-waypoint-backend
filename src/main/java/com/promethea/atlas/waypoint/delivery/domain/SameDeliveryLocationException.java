package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** Origen y destino son el mismo punto. Sale como 422 con "field":"destinationLocationId". */
public class SameDeliveryLocationException extends BusinessRuleException {

    public SameDeliveryLocationException() {
        super("El origen y el destino de la entrega deben ser puntos distintos");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("destinationLocationId");
    }
}
