package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;
import java.util.UUID;

public class InvalidDeliveryLocationException extends BusinessRuleException {

    private final String campo;

    public InvalidDeliveryLocationException(String campo, UUID id) {
        super("El punto de entrega elegido no existe o está desactivado.", id);
        this.campo = campo;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
