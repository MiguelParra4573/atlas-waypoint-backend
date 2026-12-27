package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.time.OffsetDateTime;
import java.util.Optional;

public class InvalidDeliveryWindowException extends BusinessRuleException {

    public InvalidDeliveryWindowException(OffsetDateTime inicio, OffsetDateTime fin) {
        super(
                "El fin de la ventana de entrega debe ser posterior al inicio.",
                inicio + " / " + fin);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("plannedEnd");
    }
}
