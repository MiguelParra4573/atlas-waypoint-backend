package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** Combinación o referencia inválida de origen, centro o plantilla al crear una entrega (P20). */
public class InvalidDeliveryOriginException extends BusinessRuleException {

    private final String campo;

    public InvalidDeliveryOriginException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
