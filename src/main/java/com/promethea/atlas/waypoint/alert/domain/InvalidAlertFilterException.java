package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** Un filtro de la bandeja de alertas trae un valor que no existe. */
public class InvalidAlertFilterException extends BusinessRuleException {

    private final String campo;

    public InvalidAlertFilterException(String campo, String nombre, String valor) {
        super("El filtro de " + nombre + " no es válido.", valor);
        this.campo = campo;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
