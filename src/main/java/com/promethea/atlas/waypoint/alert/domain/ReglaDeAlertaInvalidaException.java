package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** Un valor fuera de rango o un parámetro que no es del tipo; sale como 422 con el campo. */
public class ReglaDeAlertaInvalidaException extends BusinessRuleException {

    private final String campo;

    public ReglaDeAlertaInvalidaException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
