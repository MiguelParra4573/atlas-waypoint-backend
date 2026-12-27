package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** Un dato inválido de la configuración o de la consulta; sale como 422 con el campo. */
public class PicoYPlacaInvalidaException extends BusinessRuleException {

    private final String campo;

    public PicoYPlacaInvalidaException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
