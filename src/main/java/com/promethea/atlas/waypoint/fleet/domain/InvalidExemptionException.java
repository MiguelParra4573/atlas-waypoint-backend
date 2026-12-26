package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

public class InvalidExemptionException extends BusinessRuleException {

    private final String campo;

    public InvalidExemptionException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
