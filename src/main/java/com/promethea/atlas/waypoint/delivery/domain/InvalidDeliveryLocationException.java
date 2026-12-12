package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;
import java.util.UUID;

public class InvalidDeliveryLocationException extends BusinessRuleException {

    private final String campo;

    public InvalidDeliveryLocationException(String campo, UUID id) {
        super("El punto de entrega " + id + " no existe, no es un punto de entrega válido");
        this.campo = campo;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
