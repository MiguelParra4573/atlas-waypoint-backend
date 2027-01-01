package com.promethea.atlas.waypoint.kpi.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** La configuración de indicadores no es válida; sale como 422 con el campo. */
public class IndicadoresInvalidosException extends BusinessRuleException {

    public IndicadoresInvalidosException(String mensaje) {
        super(mensaje);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("indicators");
    }
}
