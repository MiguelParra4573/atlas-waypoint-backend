package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.time.OffsetDateTime;
import java.util.Optional;

public class InvalidDeliveryWindowException extends BusinessRuleException {

    public InvalidDeliveryWindowException(OffsetDateTime inicio, OffsetDateTime fin) {
        super("Ventana de entrega inválida: inicio " + inicio + ", fin " + fin);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("plannedEnd");
    }
}
