package com.promethea.atlas.waypoint.telemetry.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;

/** La lectura que mandó un dispositivo por HTTP es imposible o está incompleta: 422. */
public class LecturaInvalidaException extends BusinessRuleException {

    private static final long serialVersionUID = 1L;

    public LecturaInvalidaException(String message) {
        super(message);
    }
}
