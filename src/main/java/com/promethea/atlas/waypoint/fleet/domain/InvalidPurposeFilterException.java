package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El filtro {@code purpose} del listado no es un propósito conocido. */
public class InvalidPurposeFilterException extends BusinessRuleException {

    public InvalidPurposeFilterException() {
        super("El filtro de propósito no es válido.");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("purpose");
    }
}
