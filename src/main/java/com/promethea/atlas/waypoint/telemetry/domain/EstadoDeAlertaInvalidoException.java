package com.promethea.atlas.waypoint.telemetry.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El filtro {@code status} del historial de alertas trae un valor que no existe. */
public class EstadoDeAlertaInvalidoException extends BusinessRuleException {

    public EstadoDeAlertaInvalidoException(String valor) {
        super("El filtro de estado no es válido.", valor);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("status");
    }
}
