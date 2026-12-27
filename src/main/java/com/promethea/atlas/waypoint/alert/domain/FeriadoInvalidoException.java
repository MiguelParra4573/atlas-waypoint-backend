package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

public class FeriadoInvalidoException extends BusinessRuleException {

    private final String campo;

    public FeriadoInvalidoException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
