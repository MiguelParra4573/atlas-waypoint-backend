package com.promethea.atlas.waypoint.telemetry.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;

/**
 * El rango del recorrido está invertido o pasa del máximo (P12). Sale como 422 por {@code
 * ProblemDetailsHandler}; el código lo asume {@code V-WPT-06}.
 */
public class RangoInvalidoException extends BusinessRuleException {

    public RangoInvalidoException(String message) {
        super(message);
    }
}
