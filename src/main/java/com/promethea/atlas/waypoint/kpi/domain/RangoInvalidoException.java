package com.promethea.atlas.waypoint.kpi.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El rango pedido termina antes de empezar; la API lo responde con 422. */
public class RangoInvalidoException extends BusinessRuleException {

    public RangoInvalidoException(String mensaje) {
        super(mensaje);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("hasta");
    }
}
